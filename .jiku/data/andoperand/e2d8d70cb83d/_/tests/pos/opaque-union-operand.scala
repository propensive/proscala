// An opaque alias of `(A | B | ...) & caps.Pure` is compared with `A | B | ...`, where the
// alias is visible, each time a selection on `xs` tries the extension of `Texts`. The union
// is an operand of the alias, which is found at once; it used to be taken apart first, and
// each selection took about a second.
import scala.caps
import scala.compiletime.asMatchable

object Absent

object Arrays:
  opaque type Arr[element] = scala.Array[element]

  extension [element](array: Arr[element])
    def size: Int = array.length

object Texts:
  trait Textual[text]:
    def size(text: text): Int

  extension [text: Textual as textual](value: text)
    def size: Int = textual.size(value)

import Arrays.*
import Texts.*

object Doc:
  case object Empty
  opaque type Bcd = Arr[Double]
  type Str = String
  type Integer = Long | Bcd
  type Decimal = Double | Bcd
  type Bool = Boolean
  type Empty = Empty.type
  type Sequence = Arr[Any]
  type Mapping = Arr[Any]

  opaque type Ast <: caps.Pure =
    (Str | Integer | Decimal | Bool | Empty | Sequence | Mapping | Absent.type) & caps.Pure

  def f(root: Doc.Ast): Int = root.asMatchable match
    case xs: Arr[?] @unchecked =>
      xs.size + xs.size + xs.size + xs.size + xs.size + xs.size + xs.size + xs.size + xs.size + xs.size + xs.size + xs.size
    case _ => 0
