import lib.*

// Both cases: there is no other list.
def size(list: List[Int]): Int = list match
  case Nil       => 0
  case _ :: tail => 1 + size(tail)

@main def total(): Unit = println(s"${size(Nil)} ${size(1 +: 2 +: Nil)}")
