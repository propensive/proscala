//> using options -Zgatherable-patterns -Zspreadable-varargs -experimental

import defs.*

object WithInstance:
  import Series.given

  def describe(numbers: List[Int]): String = numbers match
    case List(first, rest*) if rest.count > 1 => s"$first+${rest.count}=${rest.total}"
    case List(_, _, rest*)                    => s"two+${rest.count}"
    case Seq(all*)                            => s"all ${all.count}"

  // the older syntax, an element type which is a type parameter, and a nested pattern
  def counts[e](boxes: Seq[Box[e]]): Int = boxes match
    case Seq(Labelled(_, inner @ _*), others*) => inner.count * 10 + others.count
    case _                                     => -1

  // an alternative may not bind, and an unbound rest is not gathered
  def unbound(numbers: Seq[Int]): Int = numbers match
    case Seq(1, _*) | Seq(2, _*) => 1
    case _                       => 0

  // the variable is the instance's `Out`
  def typed(numbers: Seq[Int]): Series[Int] = numbers match
    case Seq(_, rest*) => rest
    case _             => Series()

object WithoutInstance:
  // no instance is in scope: the variable is a `Seq`
  def rest(numbers: List[Int]): Seq[Int] = numbers match
    case List(_, rest*) => rest
    case _              => Nil

@main def Test =
  import WithInstance.*
  assert(describe(List(1, 2, 3, 4)) == "1+3=9")
  assert(describe(List(1, 2)) == "two+0")
  assert(describe(Nil) == "all 0")
  assert(counts(Seq(Box("a", Series(1, 2)), Box("b", Series()), Box("c", Series()))) == 22)
  assert(counts(Seq[Box[Int]]()) == -1)
  assert(typed(Seq(1, 2, 3)).count == 2)
  assert(WithoutInstance.rest(List(1, 2, 3)) == List(2, 3))
  // gathered once where the variable is bound, and not at all where nothing is
  val before = Series.gathers
  typed(Seq(1, 2, 3))
  assert(Series.gathers == before + 1)
  assert(unbound(Seq(2, 3)) == 1)
  assert(Series.gathers == before + 1)
  assert(restOf(Box("a", Series(1, 2, 3))) == 2)
  assert(restOf(Box("a", Series[Int]())) == -1)
