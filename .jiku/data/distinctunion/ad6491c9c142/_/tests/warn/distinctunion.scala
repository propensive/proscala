import scala.annotation.unchecked.uncheckedVariance

object Opaques:
  opaque type Text = String
  opaque type Name = String
  opaque type Id = Long
  opaque type Unset = Null
  opaque type Exhausted = Null
  val Unset: Unset = null
import Opaques.*

type Optional[value] = Unset | value
type Either2[left, right] = left | right

class Foo
class Baz
trait Shape
final class Circle extends Shape

object Concrete:
  def erased(x: List[Int] | List[String]): Unit = () // warn
  def functions(x: (Int => Int) | (String => String)): Unit = () // warn
  def opaques(x: Text | Name): Unit = () // warn
  def representation(x: Text | String): Unit = () // warn
  def nulls(x: Unset | Exhausted): Unit = () // warn
  def boxes(x: Int | Integer): Unit = () // warn
  def traits(x: Shape | Runnable): Unit = () // warn
  def literalOpaque(x: "a" | Text): Unit = () // warn
  def arrays(x: Array[String] | Array[Object]): Unit = () // warn
  def three(x: Foo | List[Int] | List[String]): Unit = () // warn

  def classes(x: Foo | Baz): Unit = ()
  def primitives(x: Int | String | Long): Unit = ()
  def literals(x: "ws" | "wss", y: 1 | 2 | 3): Unit = ()
  def literalClass(x: "a" | Int): Unit = ()
  def modules(x: None.type | Nil.type): Unit = ()
  def finals(x: Circle | Runnable): Unit = ()
  def subtype(x: Shape | Circle, y: Any | Foo): Unit = ()
  def opaqueDistinct(x: Text | Id, y: Text | Int): Unit = ()
  def primitiveArrays(x: Array[Int] | Array[Long] | Array[String], y: Array[Int] | Array[Any]): Unit = ()
  def unsetConcrete(x: Optional[Foo], y: Unset | Int): Unit = ()
  def references(x: Foo, y: Foo)(z: x.type | y.type): Unit = ()

object Abstracts:
  def param[T](x: T | Foo): Unit = () // warn
  def unset[T](x: Unset | T): Unit = () // warn
  def applied[T](x: Optional[T]): Unit = () // warn
  def two[A, B](x: A | B): Unit = () // warn
  def literal[T](x: "a" | T): Unit = () // warn
  def array[T](x: Array[T] | Array[Int]): Unit = () // warn
  def meet[T](x: (T & Shape) | Unset): Unit = ()
  def bounded[T <: Shape](x: T | Runnable): Unit = () // warn
  type Member
  def member(x: Member | Foo): Unit = () // warn

  def disjointBound[T <: Foo](x: T | Baz): Unit = ()
  def subBound[T <: Foo](x: T | Foo): Unit = ()

object Aliases:
  def nested(x: Optional[Optional[Foo]]): Unit = () // warn
  def exhausted(x: Optional[Exhausted]): Unit = () // warn
  def either(x: Either2[List[Int], List[String]]): Unit = () // warn
  def fine(x: Optional[Foo], y: Either2[Foo, Baz], z: Optional[List[Optional[Foo]]]): Unit = ()

object OptOuts:
  def tpe[T](x: (T | Foo) @unchecked): Unit = ()
  def member[T](x: T @unchecked | Foo): Unit = ()
  def param[T](@unchecked x: Optional[T]): Unit = ()
  @unchecked def method[T](x: Optional[T]): Optional[T] =
    val y: T | Foo = x.asInstanceOf[T]
    x
  @unchecked class Cell[T](val x: Optional[T])
  @unchecked type Maybe[T] = Unset | T | Exhausted
  def after[T](x: T | Foo): Unit = () // warn

object TrustedAlias:
  @unchecked type Trusted[value] = Unset | value
  def abstracts[T](x: Trusted[T], y: Trusted[List[T]]): Trusted[T] = x
  type Member
  def member(x: Trusted[Member]): Unit = ()
  def collides(x: Trusted[Exhausted]): Unit = () // warn
  def nested(x: Trusted[Trusted[Foo]]): Unit = () // warn
  def direct[T](x: Unset | T): Unit = () // warn

object Inferred:
  def collapse[T](x: T): Optional[T] @unchecked = x
  val exhausted = collapse[Exhausted](null.asInstanceOf[Exhausted]) // warn
  def lists[T](x: T, c: Boolean) = List(if c then x else Foo()) // warn // warn
  val absorbed = collapse[Optional[Foo]](Unset)
  def merged(c: Boolean): List[Int] | List[String] @unchecked = Nil
  val sameHead = merged(true)
  val fine = collapse(Foo())
  def generic[T](x: T) = collapse(x)

object Scoped:
  def local[T](value: T): Unit =
    case class Bar()
    val x: Option[T | Bar] = Some(value)

  def reentrant[T](value: T): Unit =
    case class Bar()
    val x: Option[T | Bar] = Some(value) // warn
    reentrant[Bar](Bar())

  def inferredReentry[T](value: T, depth: Int): Unit =
    case class Bar()
    val x: Option[T | Bar] = Some(value) // warn
    if depth > 0 then inferredReentry(Bar(), depth - 1)

  def recursive[T](value: T, depth: Int): Unit =
    case class Bar()
    val x: Option[T | Bar] = Some(value)
    if depth > 0 then recursive[T](value, depth - 1)
    recursive[String]("", 0)

  def forwarded[T](value: T): Unit =
    case class Bar()
    def helper[U](u: U): Unit = forwarded[U](u)
    val x: T | Bar = value // warn
    helper(Bar())

  def topType[T](value: T): Unit =
    case class Bar()
    val x: T | Bar = value // warn
    topType[Any](Bar())

class Producer[medium]:
  private var ready: medium | Producer.Done.type = Producer.Done
  private def take(): medium | Producer.Done.type = ready

object Producer:
  private object Done
  def text: Producer[String] = Producer[String]()

class Leaky[medium]:
  private var ready: medium | Leaky.Done.type = Leaky.Done // warn

object Leaky:
  private object Done
  private def leak = Leaky[Done.type]()

class Public[medium]:
  var ready: medium | Public.Done.type = Public.Done // warn

object Public:
  object Done

class Outer[T]:
  class Inner
  val x: T | Inner = null.asInstanceOf[T] // warn
