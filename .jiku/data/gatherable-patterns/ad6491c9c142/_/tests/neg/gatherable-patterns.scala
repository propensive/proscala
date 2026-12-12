//> using options -Zgatherable-patterns -experimental

object Series:
  extension [e](series: Series[e]) def count: Int = series.length

  given [e] => (Gatherable[e] { type Out = Series[e] }) =
    new Gatherable[e]:
      type Out = Series[e]
      def gather(elements: Seq[e]): Series[e] = elements.toVector

opaque type Series[+e] = Vector[e]

object Use:
  import Series.given

  // the variable is a `Series`, not a `Seq`
  def length(numbers: Seq[Int]): Int = numbers match
    case Seq(_, rest*) => rest.length // error
    case _             => 0

  def seq(numbers: Seq[Int]): Seq[Int] = numbers match
    case Seq(rest*) => rest // error

  def alternative(numbers: Seq[Int]): Int = numbers match
    case Seq(1, rest*) | Seq(2, _*) => 1 // error
    case _                          => 0

object NoInstance:
  // no instance is in scope: the variable is a `Seq`, which has no `count`
  def count(numbers: Seq[Int]): Int = numbers match
    case Seq(_, rest*) => rest.count // error
    case _             => 0
