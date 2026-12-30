import java.nio.file.{Files, Paths}

import dotty.tools.dotc.interfaces.Diagnostic
import dotty.tools.dotc.interactive.LogicalPackagesProvider

// Types `Use.scala` with an `InteractiveDriver` whose other sources are found on a logical
// source path, as the presentation compiler's are: the package is made of an outline of
// each, by `LogicalPackagesProvider`.
object Repro:
  def main(args: Array[String]): Unit =
    val Array(sourcePath, use, classpath) = args
    val settings = List("-Ylogical-package-loading", "-sourcepath", sourcePath, "-classpath", classpath, "-color:never", "-source:3.3")
    val provider = new LogicalPackagesProvider(sourcePath)
    val driver = new Base(settings, provider)
    val file = Paths.get(use)
    val errors = driver.run(file.toUri, Files.readString(file)).filter(_.level == Diagnostic.ERROR)
    errors.foreach(error => println(error.message.linesIterator.next()))
    println(s"errors: ${errors.size}")
