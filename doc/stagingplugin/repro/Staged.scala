import scala.quoted.*, staging.*

// Stages one quote, with the compiler settings it is given, and runs it.
object Staged:
  def main(args: Array[String]): Unit =
    given Compiler =
      Compiler.make(getClass.getClassLoader.nn)
        ( using Compiler.Settings.make(Some(args(0)), args.drop(1).toList) )

    val reverse: String => String = run('{ (text: String) => text.reverse })
    println(reverse("abc"))
