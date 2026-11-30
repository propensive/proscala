object Opaques:
  opaque type Text = String
  opaque type Name = String
  opaque type Unset = Null
  val Unset: Unset = null

import Opaques.*

type Optional[value] = Unset | value

// One class once type arguments are erased.
def erased(value: List[Int] | List[String]): String = value match
  case _: List[?] => "a list of something"

// Two opaque types with one representation.
def opaques(value: Text | Name): Unit = ()

// `element` could be `Unset`: an absent element then looks like the end.
trait Source[element]:
  def next(): element | Unset

// `Optional[Optional[Int]]` is `Unset | Unset | Int`, which is `Optional[Int]`.
def nested(value: Optional[Optional[Int]]): Unit = ()
