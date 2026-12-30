package dotty.tools.dotc

import java.net.URI

// Types one file again and again with an `InteractiveDriver`, a comment changed at its end
// each time, and says how many sources the compiler's map of magic headers holds. The map
// is `private[dotc]`, which is why this is in that package.
class Probe(settings: List[String]) extends Base(settings):
  def kept: Int = currentCtx.base.magicHeaderCache.size

object Repro:
  def main(args: Array[String]): Unit =
    val driver = Probe(List("-classpath", args(0), "-color:never"))
    val uri = URI("file:///Repro.scala")
    def run(n: Int): Unit =
      val diagnostics = driver.run(uri, s"object Subject:\n  def twice(n: Int): Int = n + n\n// $n\n")
      assert(diagnostics.isEmpty, diagnostics)
    (1 to 2).foreach(run)
    val early = driver.kept
    (3 to 50).foreach(run)
    val late = driver.kept
    println(s"sources kept after 2 runs: $early; after 50 runs: $late")
    println(if late > early then "grows" else "level")
