//> using options -Zspreadable-varargs -experimental

// no permission was given for `Sealed`
final class Sealed[+e](val elements: List[e])

object Elements:
  def unapplySeq(text: String): Sealed[String] = Sealed(text.split('.').toList)

// an `Array` may be spliced, but is no sequence to match
final class Buffer[e](val elements: Array[e])

object Buffer:
  given [e] => (Spreadable[Buffer[e]] { type Out = Array[e] }) =
    new Spreadable[Buffer[e]]:
      type Out = Array[e]
      def spread(value: Buffer[e]): Array[e] = value.elements

object Buffered:
  def unapplySeq(text: String): Buffer[String] = Buffer(text.split('.'))

// a product which is no tuple is not made again
final class Chain[+e](val elements: List[e])

object Chain:
  given [e] => (Spreadable[Chain[e]] { type Out = List[e] }) =
    new Spreadable[Chain[e]]:
      type Out = List[e]
      def spread(value: Chain[e]): List[e] = value.elements

case class Counted(count: Int, chain: Chain[String])

object Counting:
  def unapplySeq(text: String): Counted = Counted(text.length, Chain(text.split('.').toList))

def first(text: String): String = text match
  case Elements(head, _*) => head // error // error
  case Buffered(head, _*) => head // error // error
  case Counting(_, head, _*) => head // error // error
  case _ => ""
