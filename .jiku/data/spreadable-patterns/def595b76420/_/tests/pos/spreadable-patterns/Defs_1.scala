//> using options -Zspreadable-varargs -experimental

package defs

object Series:
  def apply[e](elements: e*): Series[e] = elements.toVector

  given [e] => (Spreadable[Series[e]] { type Out = Vector[e] }) =
    new Spreadable[Series[e]]:
      type Out = Vector[e]
      def spread(value: Series[e]): Vector[e] = value

opaque type Series[+e] = Vector[e]

final class Chain[+e](val elements: List[e])

object Chain:
  given [e] => (Spreadable[Chain[e]] { type Out = List[e] }) =
    new Spreadable[Chain[e]]:
      type Out = List[e]
      def spread(value: Chain[e]): List[e] = value.elements

case class Box[+e](label: String, contents: Series[e])

// a type parameter, inferred from the selector
object Contents:
  def unapplySeq[e](box: Box[e]): Series[e] = box.contents

object Labelled:
  def unapplySeq[e](box: Box[e]): Some[(String, Series[e])] = Some((box.label, box.contents))

// a context parameter after the selector
class Separator(val char: Char)

object Split:
  def unapplySeq(text: String)(using separator: Separator): Option[Chain[String]] =
    if text.isEmpty then None else Some(Chain(text.split(separator.char).toList))

object Parts:
  def unapplySeq(text: String): (Int, Chain[String]) =
    (text.length, Chain(text.split('.').toList))

// a pattern in the body of an inline method is read from TASTy where it is used
inline def labelOf[e](box: Box[e]): String = box match
  case Labelled(label, _, _*) => label
  case Labelled(_)            => "empty"
  case _                      => "one"

inline def lengthOf(text: String): Int = text match
  case Parts(length, _*) => length
