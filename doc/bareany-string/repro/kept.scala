object Kept:
  def main(args: Array[String]): Unit =
    val text: String = new String(Array('a', 'b')) + "c"
    val chars: CharSequence = text
    println(text + " " + String.valueOf(chars.length) + " " + (text == "abc"))
