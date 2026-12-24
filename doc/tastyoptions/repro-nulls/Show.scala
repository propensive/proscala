package app

object Show:
  def text[T](value: T): String = value.toString
  def first(s: String | Null): String | Null = List(s, null).head

  def main(args: Array[String]): Unit =
    println(try text[String | Null](null) catch case _: NullPointerException => "thrown")
