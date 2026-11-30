import scala.annotation.internal.distinct

object Opaques:
  opaque type Unset = Null
  val Unset: Unset = null
import Opaques.*

@unchecked type Optional[value] = Unset | value

class Foo

object Probe:
  @distinct @unchecked def probe[value, absent](found: Option[value], absent: absent): value | absent =
    found.getOrElse(absent)

  def one(found: Option[Foo]) = probe(found, Unset)
  def two(found: Option[Optional[Foo]]) = probe(found, Unset) // warn
  def explicit(found: Option[Optional[Foo]]) = probe[Optional[Foo], Unset](found, Unset) // warn
  def generic[T](found: Option[T]) = probe(found, Unset)
  def unmarked[value](found: Option[value]): Optional[value] = if found.isEmpty then Unset else found.get
  def fine(found: Option[Optional[Foo]]) = unmarked(found)

object Params:
  def only[@distinct left, right](x: Optional[left], y: Optional[right]): Unit = ()
  def left = only[Optional[Foo], Foo](Unset, Unset) // warn
  def right = only[Foo, Optional[Foo]](Unset, Unset)

class Promise[result]:
  @distinct def apply(): Optional[result] = Unset
  def unchecked(): Optional[result] = Unset

class Cell[@distinct result]:
  def get: Optional[result] = Unset
  def size: Int = 0

object Classes:
  def promise(p: Promise[Optional[Foo]], q: Promise[Foo]) =
    q()
    q.unchecked()
    p.unchecked()
    p() // warn
  def cell(c: Cell[Optional[Foo]], d: Cell[Foo]) =
    d.get
    c.size
    c.get // warn
  def generic[T](p: Promise[T], c: Cell[T]) = (p(), c.get)

trait Probing:
  type Self
  type Result
  @distinct def probe(value: Self, index: Int): Optional[Result]

trait Applicable:
  type Self
  @distinct type Result
  def probe(value: Self, index: Int): Optional[Result]
  def access(value: Self, index: Int): Result

object Members:
  def plain(p: Probing { type Self = List[Foo]; type Result = Foo }, xs: List[Foo]) = p.probe(xs, 0)
  def nested(p: Probing { type Self = List[Optional[Foo]]; type Result = Optional[Foo] }, xs: List[Optional[Foo]]) =
    p.probe(xs, 0) // warn
  def unknown(p: Probing)(xs: p.Self) = p.probe(xs, 0)
  def member(a: Applicable { type Self = Int; type Result = Optional[Foo] }) =
    a.access(0, 0)
    a.probe(0, 0) // warn

extension [@distinct value](xs: List[value])
  def at(index: Int): Optional[value] = if index < xs.length then xs(index) else Unset

object Extensions:
  def plain(xs: List[Foo]) = xs.at(0)
  def nested(xs: List[Optional[Foo]]) = xs.at(0) // warn

trait Indexed:
  type Self
  type Result
  @distinct def probe(value: Self, index: Int): Optional[Result]

given lists: [element] => Indexed:
  type Self = List[element]
  type Result = element
  def probe(value: List[element], index: Int): Optional[element] =
    if index < value.length then value(index) else Unset

extension [value](value: value)(using indexed: Indexed { type Self = value })
  transparent inline def at(index: Int): Optional[indexed.Result] = indexed.probe(value, index)

object Inlines:
  def plain(xs: List[Foo]) = xs.at(0)
  def nested(xs: List[Optional[Foo]]) = xs.at(0) // warn
  def generic[T](xs: List[T]) = xs.at(0)

object Overrides:
  class Table[key, value] extends Probing:
    type Self = Map[key, value]
    type Result = value
    def probe(value: Self, index: Int): Optional[value] = Unset

  def plain(table: Table[Int, Foo], map: Map[Int, Foo]) = table.probe(map, 0)
  def nested(table: Table[Int, Optional[Foo]], map: Map[Int, Optional[Foo]]) = table.probe(map, 0) // warn
