import java.net.URI

import dotty.tools.dotc.core.Contexts.Context
import dotty.tools.dotc.core.Symbols.defn
import dotty.tools.dotc.core.Types.ErrorType

// A new `InteractiveDriver` types `object A`, and then a source which joins `Unit` with
// another type. `scala.Unit` is the class of the result of A's constructor, and nothing in A
// completes it.
object Repro:
  val a: String = "object A\n"
  val b: String = "object B:\n  def b(x: Boolean) = if x then () else \"\"\n"

  def main(args: Array[String]): Unit =
    val driver = new Base(List("-color:never", "-classpath", args(0))) {}
    def spoiled: Boolean =
      given Context = driver.currentCtx
      defn.UnitClass.infoOrCompleter.isInstanceOf[ErrorType]
    val first = driver.run(URI("file:///A.scala"), a)
    println(s"A is typed, with ${first.size} diagnostics; the info of scala.Unit is ${if spoiled then "an error" else "as it was"}")
    val whole =
      try
        val second = driver.run(URI("file:///B.scala"), b)
        println(s"B is typed, with ${second.size} diagnostics")
        !spoiled && second.isEmpty
      catch case error: AssertionError =>
        println(s"B threw $error")
        error.getStackTrace.take(3).foreach(frame => println(s"  at $frame"))
        false
    println(if whole then "whole" else "spoiled")
