import java.net.URI
import java.util.concurrent.CountDownLatch

import dotty.tools.FatalError
import dotty.tools.dotc.Compiler
import dotty.tools.dotc.core.Contexts.Context
import dotty.tools.dotc.core.Phases.Phase
import dotty.tools.dotc.interactive.InteractiveCompiler
import dotty.tools.dotc.interactive.InteractiveDriver.Outcome

// A driver with a compiler of its own, which has a phase between the parser and the typer.
// The phase says when a file has been parsed, and fails when it is told to.
// (`Base` is `InteractiveDriver`, with the arguments it is constructed with.)
class Session(settings: List[String]) extends Base(settings):
  @volatile var parsed: CountDownLatch = CountDownLatch(1)
  @volatile var failing: Boolean = false

  override protected def newCompiler(using Context): Compiler = new InteractiveCompiler:
    override def phases: List[List[Phase]] =
      val parser :: rest = super.phases: @unchecked
      parser :: List(new Parsed(Session.this)) :: rest

  // Compile, and cancel the run `delay` milliseconds after the file is parsed.
  // Gives the outcome, and how long the run went on after it was cancelled.
  def cancelled(uri: URI, source: String, delay: Long): (Outcome, Long) =
    parsed = CountDownLatch(1)
    @volatile var at = 0L
    val canceller = Thread: () =>
      parsed.await()
      Thread.sleep(delay)
      at = System.currentTimeMillis
      cancel()
    canceller.start()
    val outcome = compile(uri, source)
    val end = System.currentTimeMillis
    canceller.join()
    (outcome, end - at)

class Parsed(session: Session) extends Phase:
  def phaseName: String = "parsed"
  protected def run(using Context): Unit =
    if session.failing then throw FatalError("told to fail")
    session.parsed.countDown()

object Repro:
  // A file which takes seconds to type: many small definitions
  def slow(name: String, size: Int): String =
    (1 to size).map: n =>
      s"  def d$n(xs: List[Int]): String = xs.map(_ + $n).filter(_ > 0).map(x => (x, x.toString)).toMap.mkString"
    .mkString(s"object $name:\n", "\n", "\n")

  // A file with an error for which an import is suggested, where each test of a given
  // which might be imported outlasts the half second it is allowed. The error before it
  // is there because the driver's reporter reads the message of a second error, to see
  // whether to hide it, and reading it is what makes the suggestion: that of a file's
  // only error is made later, when the diagnostic is read, after the run.
  def suggesting: String =
    val givens = (1 to 40).map(n => s"  given w$n: (Chain[$depth]) => Wanted = new Wanted {}").mkString("\n")
    s"""|package suggest
        |
        |trait Z
        |trait S[N]
        |trait Chain[N]
        |object Chain:
        |  given Chain[Z] = new Chain[Z] {}
        |  given [N] => (Chain[N], Chain[N]) => Chain[S[N]] = new Chain[S[N]] {}
        |trait Wanted
        |object Hidden:
        |$givens
        |object Use:
        |  val first: Int = ""
        |  val wanted = summon[Wanted]
        |""".stripMargin

  private def depth: String = (1 to 24).foldLeft("Z")((tpe, _) => s"S[$tpe]")

  def timed[T](body: => T): (T, Long) =
    val start = System.currentTimeMillis
    val result = body
    (result, System.currentTimeMillis - start)

  def check(what: String)(holds: Boolean): Unit =
    if holds then println(s"ok: $what") else
      println(s"FAILED: $what")
      sys.exit(1)

  def main(args: Array[String]): Unit =
    val size = args(0).toInt
    val session = Session(List("-color:never", "-Xno-enrich-error-messages", "-Ximplicit-search-limit", "1000000000", "-Ximport-suggestion-timeout", "8000", "-classpath", args(1)))
    val file = URI("file:///Slow.scala")

    // 1. the subclass's compiler is the one used
    val first = session.compile(file, "object Slow:\n  def small: Int = 1\n")
    check("the subclass's compiler made the run")(session.parsed.getCount == 0)
    check("a short file finished without errors")(first == Outcome.Finished(Nil))
    val trees = session.openedTrees(file)
    val source = session.openedFiles(file)

    // how long the long file takes when nothing stops it
    val (whole, full) = timed(session.compile(URI("file:///Other.scala"), slow("Other", size)))
    check("the long file finished without errors")(whole == Outcome.Finished(Nil))

    // 2. a run cancelled from another thread
    val ((outcome, after), all) = timed(session.cancelled(file, slow("Slow", size), 100))
    println(s"the long file took ${full}ms; cancelled, ${all}ms, of which ${after}ms after the cancellation")
    check("the cancelled run says it was cancelled")(outcome == Outcome.Cancelled)
    check("it returned promptly")(all < full/2)
    check("the file's trees are those of the run before")(session.openedTrees(file) eq trees)
    check("the file's source is that of the run before")(session.openedFiles(file) eq source)

    val (again, warm) = timed(session.compile(file, slow("Slow", size)))
    check("the same file then finished without errors")(again == Outcome.Finished(Nil))
    check("and its trees are new")(session.openedTrees(file) ne trees)

    // 2a. runs cancelled wherever typing has got to. What a cancelled typer has not
    // reached has the wildcard for its type, and the code which asked for it may throw
    // on that (`java.lang.Error: unexpected type`, from an application whose function
    // was not typed): such a run is cancelled too, and throws nothing. A run the
    // cancellation comes too late for has finished.
    val outcomes = (0 until 60).map: n =>
      session.cancelled(file, slow("Slow", size), (n*7919L)%(warm/3 + 1))(0)
    println(s"of 60 runs cancelled at different moments, ${outcomes.count(_ == Outcome.Cancelled)} were cancelled")
    check("runs cancelled at any moment were cancelled or had finished"):
      outcomes.forall(outcome => outcome == Outcome.Cancelled || outcome == Outcome.Finished(Nil))
    check("and the file then finished without errors")(session.compile(file, slow("Slow", size)) == Outcome.Finished(Nil))

    // 3. a run which meets a fatal error
    session.failing = true
    val newer = session.openedTrees(file)
    val failed = session.compile(file, "object Slow:\n  def other: Int = 2\n")
    session.failing = false
    check("a run which met a fatal error says so"):
      failed match
        case Outcome.Failed(error) => error.getMessage == "told to fail"
        case _                     => false
    check("and the file's trees are those of the run before")(session.openedTrees(file) eq newer)

    // 4. a cancellation which arrives while an import is being suggested
    val (searched, search) = timed(session.cancelled(URI("file:///Use.scala"), suggesting, 1200))
    println(s"cancelled during an import suggestion: ${search}ms, of which ${searched(1)}ms after the cancellation")
    check("a run cancelled during an import suggestion says it was cancelled")(searched(0) == Outcome.Cancelled)
    check("it returned promptly")(searched(1) < 1000)
    println("done")
