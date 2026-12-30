import java.lang.ref.WeakReference
import java.nio.file.Paths

import dotty.tools.dotc.core.Contexts.Context
import dotty.tools.dotc.core.Names.termName
import dotty.tools.dotc.core.Symbols.*
import dotty.tools.dotc.interactive.LogicalPackagesProvider
import dotty.tools.dotc.interfaces.Diagnostic

// Types one file thirty times with an `InteractiveDriver`, a comment changed at its end each
// time, as a language server types a file which is being edited. The file is
// `proj/Subject.scala`, which is not on disk: an object with a nested class of 300 methods.
// `proj/Other.scala`, on the source path, names that class.
object Repro:
  def subject(n: Int): String =
    (1 to 300).map: i =>
      s"    def d$i(xs: List[Int]): String = xs.map(_ + $i).filter(_ > 0).map(x => (x, x.toString)).toMap.mkString"
    .mkString("package proj\n\nobject Subject:\n  class Item:\n    def other: Int = Other.use(this)\n", "\n", s"\n// $n\n")

  // What is held after a full collection, in megabytes
  def held(): Long =
    for _ <- 1 to 4 do { System.gc(); Thread.sleep(50) }
    (Runtime.getRuntime.totalMemory - Runtime.getRuntime.freeMemory) / 1000000

  def main(args: Array[String]): Unit =
    val Array(sourcePath, classpath) = args
    val settings = List("-Ylogical-package-loading", "-sourcepath", sourcePath, "-classpath", classpath, "-color:never")
    val driver = new Base(settings, new LogicalPackagesProvider(sourcePath))
    val uri = Paths.get(sourcePath, "proj", "Subject.scala").toUri
    var third: (WeakReference[AnyRef], WeakReference[AnyRef]) | Null = null
    var early = 0L
    for n <- 1 to 30 do
      val errors = driver.run(uri, subject(n)).filter(_.level == Diagnostic.ERROR)
      if errors.nonEmpty then
        errors.foreach(error => println(error.message))
        sys.exit(1)
      if n == 3 then
        given Context = driver.currentCtx
        val item = requiredClass("proj.Subject.Item")
        third = (WeakReference(item), WeakReference(item.info.decl(termName("d150")).symbol))
      if n == 10 then early = held()
    val late = held()
    val (cls, method) = third.nn
    println(s"of the third run, collected: the class's symbol ${cls.get == null}, a method's symbol ${method.get == null}")
    println(s"held after 10 runs: $early MB; after 30 runs: $late MB")
    println(if late > early + early / 4 then "grows" else "level")
