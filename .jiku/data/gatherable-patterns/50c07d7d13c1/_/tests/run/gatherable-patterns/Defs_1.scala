//> using options -Zgatherable-patterns -Zspreadable-varargs -experimental

package defs

object Series:
  var gathers: Int = 0

  def apply[e](elements: e*): Series[e] = elements.toVector

  extension [e](series: Series[e])
    def total(using numeric: Numeric[e]): e = series.sum
    def count: Int = series.length
    def tally: Int = series.length   // no member of `Vector`, which `Series` is in this file

  given [e] => (Spreadable[Series[e]] { type Out = Vector[e] }) =
    new Spreadable[Series[e]]:
      type Out = Vector[e]
      def spread(value: Series[e]): Vector[e] = value

  given [e] => (Gatherable[e] { type Out = Series[e] }) =
    new Gatherable[e]:
      type Out = Series[e]
      def gather(elements: Seq[e]): Series[e] = { gathers += 1; elements.toVector }

opaque type Series[+e] = Vector[e]

case class Box[+e](label: String, contents: Series[e])

object Labelled:
  def unapplySeq[e](box: Box[e]): (String, Series[e]) = (box.label, box.contents)

// a pattern in the body of an inline method is read from TASTy where it is used,
// and binds as the instance in scope here says
inline def restOf[e](box: Box[e]): Int =
  import Series.given
  box match
    case Labelled(_, _, rest*) => rest.tally
    case _                     => -1
