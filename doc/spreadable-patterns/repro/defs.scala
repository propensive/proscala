package defs

// A collection that is not a `Seq`: an opaque alias over `Vector`, with its own
// API, and permission to be spread.
object Series:
  def apply[e](elements: e*): Series[e] = elements.toVector

  extension [e](series: Series[e])
    def count: Int = series.length

  given [e] => (Spreadable[Series[e]] { type Out = Vector[e] }) =
    new Spreadable[Series[e]]:
      type Out = Vector[e]
      def spread(value: Series[e]): Vector[e] = value

opaque type Series[+e] = Vector[e]

// A collection with no relationship to the standard ones: it is converted.
final class Chain[+e](val elements: List[e])

object Chain:
  given [e] => (Spreadable[Chain[e]] { type Out = List[e] }) =
    new Spreadable[Chain[e]]:
      type Out = List[e]
      def spread(value: Chain[e]): List[e] = value.elements

// A collection whose author gave no permission.
final class Sealed[+e](val elements: List[e])
