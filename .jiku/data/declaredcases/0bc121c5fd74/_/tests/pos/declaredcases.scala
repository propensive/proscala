//> using options -Zdeclared-cases -Werror

// A list which is an opaque type, with a value for the empty list and an extractor for the
// rest: top-level, so the type is a member of a package object and its companion is not.
package lists:
  final class Cell[+A](val head: A, val tail: Cell[A] | Null)

  opaque type Lst[+A] = Cell[A] | Null

  val Empty: Lst[Nothing] = null
  def wrap[A](cell: Cell[A] | Null): Lst[A] = cell
  def unwrap[A](list: Lst[A]): Cell[A] | Null = list

  object `+:`:
    final class View[A](cell: Cell[A] | Null):
      def isEmpty: Boolean = cell == null
      def get: this.type = this
      def _1: A = cell.nn.head
      def _2: Lst[A] = wrap(cell.nn.tail)

    def unapply[A](list: Lst[A]): View[A] = View(unwrap(list))

  object Lst:
    type Cases[A] = Empty.type | +:.type

// A type with no parameters, whose cases are extractors of every kind, in an object.
object Jsons:
  opaque type Json = Any

  object Json:
    type Cases = JNull.type | JFlag.type | JNumber.type | JItems.type

    def apply(value: Any): Json = value

  val JNull: Json = null

  object JFlag:
    def unapply(json: Json): Boolean = json.isInstanceOf[Boolean]

  object JNumber:
    def unapply(json: Json): Option[Double] = json match
      case number: Double => Some(number)
      case _              => None

  object JItems:
    def unapplySeq(json: Json): Option[Seq[Json]] = json match
      case items: Seq[?] => Some(items)
      case _             => None

// A type whose cases depend on its arguments, which a match type works out.
object Vecs:
  sealed trait Nat
  final class Zero extends Nat
  final class Succ[N <: Nat] extends Nat

  opaque type Vec[N <: Nat, +A] = List[A]

  val VNil: Vec[Zero, Nothing] = Nil

  object VCons:
    def unapply[N <: Nat, A](vec: Vec[Succ[N], A]): Option[(A, Vec[N, A])] = vec match
      case head :: tail => Some((head, tail))
      case Nil          => None

  object Vec:
    type Cases[N <: Nat, A] = N match
      case Zero    => VNil.type
      case Succ[n] => VCons.type

// A trait which is not sealed, and is declared to have no implementations but these.
trait Shape
case class Circle(radius: Double) extends Shape
case class Square(side: Double) extends Shape
object Shape:
  type Cases = Circle | Square

trait Marked

object uses:
  import lists.*, Jsons.*, Vecs.*

  def size(list: Lst[Int]): Int = list match
    case Empty     => 0
    case _ +: tail => 1 + size(tail)

  def few[T](list: Lst[T]): Int = list match
    case Empty       => 0
    case _ +: Empty  => 1
    case _ +: _ +: _ => 2

  def maybe(list: Option[Lst[String]]): Int = list match
    case None         => 0
    case Some(Empty)  => 1
    case Some(_ +: _) => 2

  def pair(lists: (Lst[Int], Lst[Int])): Int = lists match
    case (Empty, _)       => 0
    case (_ +: _, Empty)  => 1
    case (_ +: _, _ +: _) => 2

  // a list which is something else too is still one or the other
  def marked(list: Lst[Int] & Marked): Int = list match
    case Empty  => 0
    case _ +: _ => 1

  def kind(json: Json): Int = json match
    case JNull          => 0
    case JFlag()        => 1
    case JNumber(_)     => 2
    case JItems(items*) => 3

  def none(vec: Vec[Zero, Int]): Int = vec match
    case VNil => 0

  def two(vec: Vec[Succ[Succ[Zero]], Int]): Int = vec match
    case VCons(first, VCons(second, VNil)) => first + second

  // the match type does not reduce: nothing is known, and nothing is checked
  def some[N <: Nat](vec: Vec[N, Int]): Int = vec match
    case VNil => 0

  def area(shape: Shape): Double = shape match
    case Circle(radius) => radius*radius*3
    case square: Square => square.side*square.side
