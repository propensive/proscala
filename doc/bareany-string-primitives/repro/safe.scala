extension (left: Int)
  // addition which does not overflow in silence
  infix def +(right: Int): Option[Int] =
    val sum = Primitive.+(Primitive.toLong(left), Primitive.toLong(right))
    if Primitive.toLong(Primitive.toInt(sum)) == sum then Some(Primitive.toInt(sum)) else None

  // division which does not throw
  infix def /(right: Int): Option[Int] =
    if right == 0 then None else Some(Primitive./(left, right))

  // an operation which stays the primitive one, and folds a constant as it does
  transparent inline infix def *(inline right: Int): Int = Primitive.*(left, right)

object Test:
  def main(args: Array[String]): Unit =
    val big = Int.MaxValue
    val six: 6 = 2 * 3
    println(s"${big + 1} ${1 + 2} ${7 / 0} ${7 / 2} $six")
