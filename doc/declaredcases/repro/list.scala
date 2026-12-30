package lib

// A list which is an opaque type: outside this file it is no class, and has no subclasses.
final class Cell[+A](val head: A, val tail: Cell[A] | Null)

opaque type List[+A] = Cell[A] | Null

// The empty list is a value,
val Nil: List[Nothing] = null

extension [A](list: List[A])
  def empty: Boolean = list == null
  def head: A = list.nn.head
  def tail: List[A] = list.nn.tail

extension [A](head: A) def +: (tail: List[A]): List[A] = Cell(head, tail)

// and every other list is what this extractor matches.
object `::`:
  final class View[A](list: List[A]):
    def isEmpty: Boolean = list.empty
    def get: this.type = this
    def _1: A = list.head
    def _2: List[A] = list.tail

  def unapply[A](list: List[A]): View[A] = View(list)

object List:
  // What a `List[A]` consists of: read under `-Zdeclared-cases`, and an ordinary type without.
  type Cases[A] = Nil.type | ::.type
