extension (text: String)
  // the number of characters, where `String.length` is that of UTF-16 code units
  def length: Int = Primitive.codePointCount(text, 0, Primitive.length(text))

  // the character at an index, if there is one, where `String.charAt` throws
  def charAt(index: Int): Option[Char] =
    if index < 0 || index >= Primitive.length(text) then None
    else Some(Primitive.charAt(text, index))

object Test:
  def main(args: Array[String]): Unit =
    val text = "a\uD83D\uDE00"
    println("" + text.length + " " + text.charAt(0) + " " + text.charAt(9))
