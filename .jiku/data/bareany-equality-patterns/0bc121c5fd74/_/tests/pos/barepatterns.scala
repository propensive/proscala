//> using options -Zbare-equality -Zbare-patterns -experimental -Werror

import scala.Universal

trait Eq[-L, -R]:
  def equal(left: L, right: R): Boolean

final class Name(val text: String)

object Eq:
  given Eq[Name, Name] = (left, right) => left.text.equalsIgnoreCase(right.text)
  given Eq[String, String] = (left, right) => Universal.equal(left, right)

extension [L](left: L)
  def ==[R](right: R)(using eq: Eq[L, R]): Boolean = eq.equal(left, right)

// a stable identifier is matched by the `==` in scope, wherever the pattern is
def matched(name: Name, expected: Name, other: Name, option: Option[Name]): Int =
  val one = name match
    case `expected` => 1
    case `other` | `expected` => 2
    case _ => 3
  val two = option match
    case Some(`expected`) => 1
    case Some(found @ `other`) => found.text.length
    case _ => 3
  one + two

inline def inlined(name: Name, expected: Name): Boolean = name match
  case `expected` => true
  case _ => false

def useInlined(name: Name, expected: Name): Boolean = inlined(name, expected)

// what is the only value of its kind is matched as it was: a switch, or the object
enum Colour:
  case Red, Green

object Lone
final val Three = 3

def singletons(x: Any, n: Int, colour: Colour): Int =
  val one = x match
    case 1 => 1
    case "one" => 2
    case null => 3
    case None => 4
    case Lone => 5
    case _ => 6
  val two = (n: @annotation.switch) match
    case 1 => 1
    case Three => 3
    case _ => 0
  val three = colour match
    case Colour.Red => 1
    case Colour.Green => 2
  one + two + three

// a selector of the identifier's own type is not compared at all
def own(expected: Name)(name: expected.type): Int = name match
  case `expected` => 1
