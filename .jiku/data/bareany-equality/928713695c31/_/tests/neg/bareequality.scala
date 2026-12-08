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

def matched(a: Int, s: String, x: Any): Int =
  a match
    case 1 => 1 // error
    case _ => 2
  s match
    case "one" => 1 // error
    case _ => 2
  x match
    case None => 1 // error
    case text: String => 2
    case _ => 3
