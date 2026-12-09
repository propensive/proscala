//> using options -Zbare-equality -experimental

class Own:
  def ==(that: Own): Boolean = true

def test(a: Int, b: Int, s: String, t: String, x: Any, own: Own): Unit =
  a == b // error
  a != b // error
  s == t // error
  x == x // error
  1 == 1L // error
  true != false // error
  a.==(b) // error
  own == own // a class's own `==` is its member
  own != own // error
  Universal.equal(a, b)
  !Universal.equal(s, t)

enum Colour:
  case Red, Green

object Lone

final val Three = 3

// a literal, a constant, an object or an enum case is not checked as a pattern;
// any other stable identifier is
def matched(a: Int, s: String, x: Any, colour: Colour, other: Colour, name: String): Int =
  a match
    case 1 => 1
    case Three => 3
    case _ => 2
  s match
    case "one" => 1
    case null => 0
    case `name` => 3 // error
    case _ => 2
  colour match
    case Colour.Red => 1
    case `other` => 2 // error
    case _ => 3
  x match
    case None => 1
    case Lone => 4
    case 'c' => 5
    case text: String => 2
    case _ => 3
