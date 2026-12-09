//> using options -Zbare-equality -Zbare-patterns -experimental

trait Eq[-L, -R]:
  def equal(left: L, right: R): Boolean

final class Name(val text: String)

given Eq[Name, Name] = (left, right) => left.text.equalsIgnoreCase(right.text)

extension [L](left: L)
  def ==[R](right: R)(using eq: Eq[L, R]): Boolean = eq.equal(left, right)

// a stable identifier is still taken to match what it matched before it
def twice(name: Name, expected: Name): Int = name match
  case `expected` => 1
  case `expected` => 2 // warn
  case _ => 3
