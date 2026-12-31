import dotty.tools.dotc.*, core.*, Contexts.*, Phases.Phase, interactive.*
import java.nio.file.{Files, Path}

// A driver whose compiler specializes inline traits after the typer, as a driver which
// pickles what it types has to, and has a miniphase after that, as `InteractiveCompiler` has.
final class Kept(settings: List[String])
extends InteractiveDriver(settings, CachedLogicalPackage.none):
  override protected def newCompiler(using Context): Compiler = new InteractiveCompiler:
    override def phases: List[List[Phase]] =
      List(List(new parsing.Parser), List(new typer.TyperPhase), List(new transform.PostTyper),
        List(new transform.SetRootTree), List(new transform.CheckInlineTraits),
        List(new transform.SpecializeInlineTraits), List(new transform.CookComments))

object Repro:
  def main(args: Array[String]): Unit =
    val classpath = args(0)
    val file = Path.of(args(1))
    val text = new String(Files.readAllBytes(file), "UTF-8")
    val driver = new Kept(List("-color:never", "-experimental",
      "-language:experimental.inlineTraits", "-classpath", classpath))
    var whole = true
    for run <- 1 to 3 do
      try
        val diagnostics = driver.run(file.toUri, text + "\n"*run)
        given Context = driver.currentCtx
        val empty = Symbols.defn.EmptyPackageVal
        val info = empty.lastKnownDenotation.infoOrCompleter
        if diagnostics.nonEmpty || info.isInstanceOf[Types.ErrorType] then whole = false
        val state = if info.isInstanceOf[Types.ErrorType] then "an error" else "as it was"
        println(s"run $run: ${diagnostics.length} diagnostics; the empty package's info is $state")
      catch case error: Throwable =>
        whole = false
        println(s"run $run: threw $error")
    println(if whole then "whole" else "spoiled")
