import java.net.URI

import dotty.tools.dotc.Compiler
import dotty.tools.dotc.Run.SubPhase
import dotty.tools.dotc.core.Contexts.Context
import dotty.tools.dotc.core.Phases.Phase
import dotty.tools.dotc.core.Symbols.requiredModule
import dotty.tools.dotc.interactive.{InteractiveCompiler, InteractiveDriver}
import dotty.tools.dotc.interactive.InteractiveDriver.Outcome
import dotty.tools.dotc.interfaces.Diagnostic
import dotty.tools.dotc.typer.TyperPhase

// Two sources of three lines, B naming a member of A. A run of A is stopped at a known
// moment: after A's definitions have been entered in the package (the typer's indexing),
// and before any is typed. It is stopped by `cancel`, or by an exception thrown there.
class Session(classpath: String) extends Base(List("-color:never", "-classpath", classpath)):
  var stop: String = ""

  override protected def newCompiler(using Context): Compiler = new InteractiveCompiler:
    override def phases: List[List[Phase]] = super.phases.map(_.map:
      case _: TyperPhase => new TyperPhase:
        override def typeCheck(using Context)(using SubPhase): Boolean =
          if stop == "cancel" then cancel()
          if stop == "throw" then throw new IllegalStateException("thrown after indexing")
          super.typeCheck
      case phase => phase)

object Repro:
  val a: String = "package p\nobject A:\n  def a: Int = 1\n"
  val b: String = "package p\nobject B:\n  def b: Int = A.a\n"
  val uriA: URI = URI("file:///A.scala")
  val uriB: URI = URI("file:///B.scala")

  def show(outcome: => Outcome): String =
    try outcome match
      case Outcome.Finished(diagnostics) =>
        diagnostics.filter(_.level == Diagnostic.ERROR)
        . map(error => s"line ${error.position.get.line + 1}: ${error.message.linesIterator.next()}")
        . mkString("finished; errors: [", " | ", "]")
      case other => other.toString
    catch case error: Exception => s"threw $error"

  def main(args: Array[String]): Unit =
    var sound = true
    for how <- List("cancel", "throw") do
      val kept = Session(args(0))
      println(s"-- a run of A stopped by: $how")
      def step(what: String, outcome: => Outcome, clean: Boolean): Unit =
        val shown = show(outcome)
        println(s"$what $shown")
        if clean && shown != "finished; errors: []" then sound = false
      step("1. A, to its end:", kept.compile(uriA, a), true)
      step("2. B:            ", kept.compile(uriB, b), true)
      kept.stop = how
      step("3. A, stopped:   ", kept.compile(uriA, a), false)
      kept.stop = ""
      // the current context can be asked for A, which is as the first run left it
      val member =
        try
          given Context = kept.currentCtx
          requiredModule("p.A").info.member(dotty.tools.dotc.core.Names.termName("a")).info.show
        catch case error: Throwable => s"threw $error"
      println(s"   in the driver's context, A.a is: $member")
      if member != "=> Int" then sound = false
      step("4. B again:      ", kept.compile(uriB, b), true)
      step("5. A, to its end:", kept.compile(uriA, a), true)
      step("6. B again:      ", kept.compile(uriB, b), true)
    println(if sound then "sound" else "unsound")
