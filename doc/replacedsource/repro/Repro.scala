import java.lang.ref.WeakReference
import java.net.URI

import dotty.tools.dotc.core.Symbols.requiredClass
import dotty.tools.dotc.interfaces.Diagnostic

// One `InteractiveDriver`, two sources which refer to each other: each is an object with a
// nested class of 300 methods, and one method which takes the other's class. They are typed
// in turn, a comment changed at the end of each, as two documents being edited are.
object Repro:
  def source(name: String, other: String, edit: Int): String =
    (1 to 300).map: i =>
      s"    def d$i(xs: List[Int]): String = xs.map(_ + $i).filter(_ > 0).map(x => (x, x.toString)).toMap.mkString"
    .mkString(s"package p\n\nobject $name:\n  class Item:\n    def other(item: $other.Item): Int = 1\n", "\n", s"\n// $edit\n")

  // What is held after a full collection, in megabytes
  def held(): Long =
    for _ <- 1 to 4 do { System.gc(); Thread.sleep(50) }
    (Runtime.getRuntime.totalMemory - Runtime.getRuntime.freeMemory)/1000000

  def main(args: Array[String]): Unit =
    val driver = new Base(List("-color:never", "-classpath", args(0))) {}
    def typed(name: String, other: String, edit: Int): Unit =
      val errors = driver.run(URI(s"file:///$name.scala"), source(name, other, edit)).filter(_.level == Diagnostic.ERROR)
      if errors.nonEmpty && edit > 0 then { errors.foreach(error => println(error.message)); sys.exit(1) }
    typed("A", "B", 0) // B is not there yet: `Not found: B`
    typed("B", "A", 0)
    typed("A", "B", 1)
    var early: WeakReference[AnyRef] | Null = null
    var after30 = 0L
    for run <- 2 to 60 do
      if run%2 == 0 then typed("A", "B", run) else typed("B", "A", run)
      if run == 4 then early = WeakReference(requiredClass("p.A.Item")(using driver.currentCtx))
      if run == 30 then after30 = held()
    val after60 = held()
    val collected = early.nn.get == null
    println(s"of the 4th run, the symbol of A.Item was ${if collected then "collected" else "still held"}")
    println(s"held after 30 runs: $after30 MB; after 60 runs: $after60 MB")
    println(if collected && after60 - after30 < 30 then "level" else "grows")
