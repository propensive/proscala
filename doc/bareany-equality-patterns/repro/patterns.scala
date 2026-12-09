// Evidence that a `Left` may be compared with a `Right`, and how.
trait Comparable[-Left, -Right]:
  def same(left: Left, right: Right): Boolean

// a name is compared without regard to case, and defines no `equals`
final class Name(val text: String)

given Comparable[Name, Name] = (left, right) => left.text.equalsIgnoreCase(right.text)

extension [Left](left: Left)
  def ==[Right](right: Right)(using comparable: Comparable[Left, Right]): Boolean =
    comparable.same(left, right)

// each pattern is a stable identifier
def is(name: Name, expected: Name): Boolean = name match
  case `expected` => true
  case _ => false

def within(name: Option[Name], expected: Name, other: Name): String = name match
  case Some(`other` | `expected`) => "found"
  case _ => "missing"

// and in the body of an inline method, which is typed again where it is inlined
inline def inlined(name: Name, expected: Name): Boolean = name match
  case `expected` => true
  case _ => false
