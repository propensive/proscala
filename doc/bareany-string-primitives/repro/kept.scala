object Kept:
  def main(args: Array[String]): Unit =
    val count: Int = -3
    val wide: Long = count
    val boxed: java.lang.Integer = count
    val both: Boolean = count == -3 && !(count != -3 || false)
    println(s"$wide $boxed $both")
