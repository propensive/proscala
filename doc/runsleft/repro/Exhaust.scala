import java.net.URI

import dotty.tools.dotc.core.Periods

// Types a small file with one `InteractiveDriver` until the compiler has no run left to
// number, then three times more, and says what each of those did. It uses nothing the
// patch adds, so it compiles without it.
object Exhaust:
  def main(args: Array[String]): Unit =
    val driver = new Base(List("-classpath", args(0), "-color:never")) {}
    val uri = URI("file:///Exhaust.scala")
    val source = "object Subject:\n  def twice(n: Int): Int = n + n\n"
    // The last run a compiler can number: 65,535 since upstream #27006, and 131,071 before.
    // A compiler numbers its runs from 2, and the driver has made one already.
    val last = Periods.MaxPossibleRunId
    for run <- 3 to last do
      val diagnostics = driver.run(uri, source)
      assert(diagnostics.isEmpty, s"run $run: $diagnostics")
    println(s"typed without diagnostics up to the last run a compiler can number")
    // Go on for as many runs more as the second argument says, and say what the first
    // three which threw anything threw
    var thrown = 0
    var run = 0
    while run < args(1).toInt && thrown < 3 do
      run += 1
      try driver.run(uri, source)
      catch case error: Throwable =>
        thrown += 1
        println(s"run $run after the last: threw ${error.getClass.getName}")
    if thrown == 0 then println(s"the $run runs after the last threw nothing")
