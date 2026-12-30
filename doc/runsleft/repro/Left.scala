import java.net.URI

import dotty.tools.dotc.Compiler
import dotty.tools.dotc.core.Periods
import dotty.tools.dotc.interactive.InteractiveDriver.Outcome

// Types a small file with one `InteractiveDriver` for as long as the driver says it has a
// run left, checking that the number falls by one each time, and then twice more.
object Left:
  def main(args: Array[String]): Unit =
    val driver = new Base(List("-classpath", args(0), "-color:never")) {}
    val uri = URI("file:///Left.scala")
    val source = "object Subject:\n  def twice(n: Int): Int = n + n\n"
    // 65,533 since upstream #27006, and 131,069 before
    val first = driver.runsLeft
    println(s"runs left at first: $first, of the ${Periods.MaxPossibleRunId} a compiler can number")
    var runs = 0
    while driver.runsLeft > 0 do
      val before = driver.runsLeft
      driver.compile(uri, source) match
        case Outcome.Finished(Nil) => ()
        case other                 => sys.error(s"run ${runs + 1}: $other")
      assert(driver.runsLeft == before - 1, s"run ${runs + 1}: ${driver.runsLeft} left, from $before")
      runs += 1
    println(if runs == first then "runs made: as many as were left" else s"runs made: $runs")
    for attempt <- 1 to 2 do
      driver.compile(uri, source) match
        case Outcome.Failed(error: Compiler.RunsExhausted) =>
          println(s"with none left, run $attempt: failed, ${error.getMessage}")
        case other =>
          println(s"with none left, run $attempt: $other")
    println(s"runs left at last: ${driver.runsLeft}")
