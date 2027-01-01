// an `s` which takes only what is text already, where `StringContext.s` calls
// `toString` on whatever it is given
extension (context: StringContext)
  def s(arguments: String*): String = Primitive.s(context, arguments*)

object Interpolate:
  def main(args: Array[String]): Unit =
    val name = "world"
    println(s"hello $name")
