object Opaques:
  opaque type Text = String
  opaque type Unset = Null
  val Unset: Unset = null

import Opaques.*

type Optional[value] = Unset | value

// Different classes, and literals, which an equality check tells apart.
def classes(value: Int | String | List[Int]): Unit = ()
def literals(scheme: "ws" | "wss", bits: 2048 | 3072 | 4096): Unit = ()
def optional(value: Optional[Text]): Unit = ()

// A bound which leaves `Unset` out.
def bounded[element <: AnyRef](value: Optional[element]): Unit = ()

// Accepted as it is, by the person who knows why.
def unchecked[element](@unchecked value: Optional[element]): Unit = ()

// Accepted for every abstract argument, by the alias.
@unchecked type Trusted[value] = Unset | value
def trusted[element](value: Trusted[element]): Trusted[List[element]] = Unset

// `Bar` cannot be named outside `local`, where `element` is chosen, and nothing
// inside it calls `local` with a type that has instances of `Bar`.
def local[element](value: element): Unit =
  case class Bar()
  val cell: Option[element | Bar] = Some(value)

// The same for a private sentinel.
class Producer[medium]:
  private var ready: medium | Producer.Done.type = Producer.Done

object Producer:
  private object Done
