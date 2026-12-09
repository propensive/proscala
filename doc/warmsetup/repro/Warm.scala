import dotty.tools.dotc.{Compiler, Driver}
import dotty.tools.dotc.core.Contexts.*
import dotty.tools.dotc.reporting.StoreReporter
import dotty.tools.dotc.util.SourceFile

// Compiles `Checked` alone in a new compiler, and then in another which has compiled
// each `earlier` source first, each in a run of its own, and says whether a warm
// compiler reports what a new one does.
object Warm extends Driver:
  val earlier = List(
    "nothing of lib" -> "object Earlier:\n  val total = 1\n",
    "safely" -> "object Earlier:\n  def f = lib.safely\n",
    "parse" -> "object Earlier:\n  val total = lib.parse(\"1\")(using null.asInstanceOf[lib.Tactic])\n")

  val checked = """
import language.experimental.captureChecking
object Checked:
  val later = lib.safely(() => lib.parse("x"))
"""

  def compile(compiler: Compiler, base: Context, name: String, code: String): List[String] =
    val reporter = StoreReporter(null)
    given Context = base.fresh.setReporter(reporter)
    compiler.newRun.compileSources(List(SourceFile.virtual(name, code)))
    reporter.removeBufferedMessages.map(_.message.linesIterator.next().trim)

  override def main(args: Array[String]): Unit =
    def fresh(): (Compiler, Context) =
      val (_, context) = setup(args ++ Array("-Ystop-before:genBCode", "Checked.scala"), initCtx.fresh).get
      (new Compiler, context)

    val (alone, aloneContext) = fresh()
    val expected = compile(alone, aloneContext, "Checked.scala", checked)
    println(s"alone: ${expected.mkString("; ")}")

    val differing = earlier.filter: (name, code) =>
      val (warm, warmContext) = fresh()
      compile(warm, warmContext, "Earlier.scala", code)
      val found = compile(warm, warmContext, "Checked.scala", checked)
      println(s"after $name: ${if found.isEmpty then "no error" else found.mkString("; ")}")
      found != expected

    println(if differing.isEmpty then "a warm compiler agrees" else s"a warm compiler differs after ${differing.map(_(0)).mkString(", ")}")
