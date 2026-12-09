//> using options -Zbare-equality -Zbare-patterns -experimental

trait Eq[-L, -R]:
  def equal(left: L, right: R): Boolean

final class Name(val text: String)

given Eq[Name, Name] = (left, right) => left.text.equalsIgnoreCase(right.text)

extension [L](left: L)
  def ==[R](right: R)(using eq: Eq[L, R]): Boolean = eq.equal(left, right)

// the comparison which a stable identifier makes needs its evidence
def matched(name: Name, expected: Name, text: String, wanted: String, x: Any): Int =
  name match
    case `expected` => 1
    case _ => 2
  text match
    case `wanted` => 1 // error
    case "one" => 2
    case _ => 3
  x match
    case `expected` => 1 // error
    case _ => 2
