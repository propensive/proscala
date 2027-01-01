extension (left: Int)
  infix def +(right: Int): Int = -1
  def toLong: Option[Long] = None

object Shadow:
  def main(args: Array[String]): Unit =
    val three = 3
    println(s"${three + 4} ${three.toLong}")
