package demo

class First(val value: Int)
class Second(val value: String)
object Pair:
  def apply(left: Int, right: String): (First, Second) = (First(left), Second(right))

object Check:
  def main(args: Array[String]): Unit =
    val (left, right) = Pair(1, "one")
    println(if left.value == 1 && right.value == "one" then "ok" else "wrong")
