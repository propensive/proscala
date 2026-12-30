//> using options -Zdeclared-cases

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

// A declaration which is not understood declares nothing, and says so.
object Unknown:
  opaque type Number = Int
  val Zero: Number = 0
  object Odd
  object Number:
    type Cases = Zero.type | Odd.type // warn

  opaque type Box[A] = A
  val Hollow: Box[Nothing] = null.asInstanceOf[Nothing]
  object Box:
    type Cases = Hollow.type // warn

  opaque type Whole = Int
  object Whole:
    type Cases = Whole // warn

  // an object with no type for a companion declares the cases of nothing
  object Alone:
    type Cases = Odd.type

object uses:
  import lists.*, Jsons.*, Vecs.*

  def noEmpty(list: Lst[Int]): Int = list match // warn
    case _ +: _ => 1

  def noCons(list: Lst[Int]): Int = list match // warn
    case Empty => 0

  def noSingle(list: Lst[Int]): Int = list match // warn
    case Empty       => 0
    case _ +: _ +: _ => 2

  def noSecond[T](list: Option[Lst[T]]): Int = list match // warn
    case None             => 0
    case Some(Empty)      => 1
    case Some(_ +: Empty) => 2

  def redundant(list: Lst[Int]): Int = list match
    case Empty  => 0
    case _ +: _ => 1
    case _      => 2 // warn

  def noFlag(json: Json): Int = json match // warn
    case JNull          => 0
    case JNumber(_)     => 2
    case JItems(items*) => 3

  def noItems(json: Json): Int = json match // warn
    case JNull      => 0
    case JFlag()    => 1
    case JNumber(_) => 2

  def oneItem(json: Json): Int = json match // warn
    case JNull      => 0
    case JFlag()    => 1
    case JNumber(_) => 2
    case JItems(_)  => 3

  def noHead(vec: Vec[Succ[Zero], Int]): Int = vec match // warn
    case VCons(head, _) if head > 0 => head

  def noCircle(shape: Shape): Double = shape match // warn
    case Square(side) => side

  // nothing is declared, so nothing is checked
  def unknown(number: Unknown.Number): Int = number match
    case Unknown.Zero => 0

  def whole(whole: Unknown.Whole): Int = whole match
    case _ if whole.toString.isEmpty => 0
