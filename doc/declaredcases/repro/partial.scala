import lib.*

// A list of one element is not matched.
def few(list: List[Int]): Int = list match
  case Nil         => 0
  case _ :: _ :: _ => 2
