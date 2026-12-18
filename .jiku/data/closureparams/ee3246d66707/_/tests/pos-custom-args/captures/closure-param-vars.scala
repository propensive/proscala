// The type expected of a closure's parameter here is a type member of an
// instance whose type arguments are inferred, so it has capture set variables
// and is not copied into the parameter's type. The two are related before the
// body is checked, where `reading`'s inferred type is solved against the
// parameter's.
trait Cap extends caps.Control
class Box[+T]

trait Mappable[Self]:
  type Operand
  def map[E2](self: Self)(f: Operand => E2): List[E2]

class ListMappable[E, L <: List[E]] extends Mappable[L]:
  type Operand = E
  def map[E2](self: L)(f: E => E2): List[E2] = self.map(f)

object Mappable:
  given list: [E, L <: List[E]] => (Mappable[L] { type Operand = E }) = ListMappable[E, L]()

extension [S](self: S)(using m: Mappable[S])
  def each[E2](f: m.Operand => E2): List[E2] = m.map(self)(f)

class Spec[origin]:
  type Reading = Box[(origin, Cap) -> Any]

  def a(readings: List[(String, Reading)]): List[String] =
    readings.each: x =>
      val reading = x(1)
      x(0)

  def b(readings: List[(String, Reading)]): List[String] =
    readings.each: (kind, reading) =>
      kind
