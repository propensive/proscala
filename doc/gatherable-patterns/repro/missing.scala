// No `Gatherable` instance is in scope here: `rest` is a `Seq`, as ever.
def rest(numbers: List[Int]): Int = numbers match
  case List(_, rest*) => rest.sum
  case _              => 0
