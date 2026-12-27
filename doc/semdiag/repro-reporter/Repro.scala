import dotty.tools.dotc.Main
import dotty.tools.dotc.interfaces
import dotty.tools.dotc.reporting.Diagnostic

// Compiles `bad.scala`, which has a type mismatch, through the compiler's public
// entry point: with a reporter of the caller's (`supplied`), or with none (`none`).
object Repro:
  def main(args: Array[String]): Unit =
    val library = args(0)
    val supplied = args(1) == "supplied"
    val options = args.drop(2) ++ Array("-color:never", "-classpath", library, "-d", ".", "bad.scala")

    var received: List[interfaces.Diagnostic] = Nil

    val reporter = new interfaces.SimpleReporter:
      def report(diagnostic: interfaces.Diagnostic): Unit =
        if diagnostic.level == interfaces.Diagnostic.ERROR then received ::= diagnostic

    if supplied then Main.process(options, reporter, null) else Main.process(options)

    println(s"errors received: ${received.length}")

    received.foreach:
      case diagnostic: Diagnostic =>
        // the message as the compiler made it; `message` is the same with the markers taken out
        val raw = diagnostic.msg.message
        val marked = raw.exists(char => char >= '\uE000' && char <= '\uE003')
        println(s"markers: ${if marked then "yes" else "no"}")
        println(s"plain: ${diagnostic.message.linesIterator.next()}")

      case _ =>
        ()
