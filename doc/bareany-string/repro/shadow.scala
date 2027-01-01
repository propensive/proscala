extension (text: String)
  def length: Int = -1
  def charAt(index: Int): Option[Char] = None

object Shadow:
  def main(args: Array[String]): Unit =
    println(s"${"abc".length} ${"abc".charAt(0)}")
