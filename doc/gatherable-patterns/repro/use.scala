import defs.*, defs.Series.given

// `rest` is a `Series[Int]`: `total` and `count` are not members of `Seq`.
def describe(numbers: List[Int]): String = numbers match
  case List(first, rest*) if rest.count > 1 => s"$first and ${rest.count} more, totalling ${rest.total}"
  case List(first, second, rest*)           => s"$first, $second and ${rest.count} more"
  case Seq(all*)                            => s"${all.count} in all"

// The older syntax binds the same way; a sequence which is not bound is not gathered.
def tail(numbers: Seq[Int]): Int = numbers match
  case Seq(_, _, _*)    => -1
  case Seq(_, all @ _*) => all.count
  case _                => 0

@main def Test =
  println(s"${describe(List(1, 2, 3, 4))}; ${describe(List(1, 2))}; ${describe(Nil)}; ${tail(Seq(1, 2, 3))}; ${tail(Seq(7))}")
