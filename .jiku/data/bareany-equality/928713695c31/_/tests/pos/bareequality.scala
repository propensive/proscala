//> using options -Zbare-equality -Yexplicit-nulls -experimental

import scala.Universal

trait Eq[-L, -R]:
  def equal(left: L, right: R): Boolean

object Eq:
  given Eq[Int, Int] = (left, right) => Universal.equal(left, right)
  given Eq[Int, Long] = (left, right) => Universal.equal(left, right)
  given Eq[Boolean, Boolean] = (left, right) => Universal.equal(left, right)
  given Eq[String, String] = (left, right) => Universal.equal(left, right)
  given Eq[Option[Int], None.type] = (left, right) => Universal.equal(left, right)

extension [L](left: L)
  def ==[R](right: R)(using eq: Eq[L, R]): Boolean = eq.equal(left, right)
  def !=[R](right: R)(using eq: Eq[L, R]): Boolean = !eq.equal(left, right)

class Own:
  def ==(that: Own): Boolean = true

def test(a: Int, b: Int, l: Long, s: String, t: String, own: Own, option: Option[Int]): Boolean =
  a == b && a != b && a == l && s == t && s != t && true == false && own == own
  && a.==(b) && option == None

def matched(a: Int, s: String): Int =
  val one = a match
    case 1 => 1
    case _ => 2
  val two = s match
    case "one" => 1
    case _ => 2
  one + two

// the comparison is itself: a reference compared with null is not null afterwards
def length(text: String | Null): Int =
  if Universal.equal(text, null) then 0 else text.length

def lengthNot(text: String | Null): Int =
  if !Universal.equal(text, null) then text.length else 0

// a constant is folded
inline def folded(inline n: Int): String =
  inline if Universal.equal(n, 0) then "zero" else "other"

def useFolded: String = folded(0) + folded(1)

// primitives are compared as primitives, of either type
def primitive(a: Int, l: Long, c: Char, d: Double, flag: Boolean): Boolean =
  Universal.equal(a, l) && Universal.equal(c, a) && Universal.equal(d, a) && Universal.equal(flag, true)

case class Pair(left: Int, right: String)
enum Colour:
  case Red, Green

// an inline method which makes the comparison is the comparison too
extension [L](inline left: L)
  transparent inline def ===[R](inline right: R): Boolean = Universal.equal(left, right)
  transparent inline def =!=[R](inline right: R): Boolean = !Universal.equal(left, right)

def lengthInline(text: String | Null): Int = if text === null then 0 else text.length
def lengthNotInline(text: String | Null): Int = if text =!= null then text.length else 0
def mixedInline(a: Int, b: Long, s: String, t: String): Boolean = a === b && s === t && a =!= b

inline def foldedInline(inline n: Int): String = inline if n === 0 then "zero" else "other"
def useFoldedInline: String = foldedInline(0) + foldedInline(1)

// a pattern which is a literal, a constant, an object or an enum case needs no evidence,
// whatever the selector's type; any other stable identifier is compared, and needs it
object Lone

final val Three = 3

def singletons(x: Any, colour: Colour, byte: Byte, s: String, t: String): Int = x match
  case 1 => 1
  case "one" => 2
  case null => 3
  case None => 4
  case Lone => 5
  case Colour.Red => 6
  case Three => 7
  case _ =>
    colour match
      case Colour.Green => 8
      case _ =>
        byte match
          case Three => 9
          case _ =>
            s match
              case `t` => 10
              case _ => 11

// a hash is `Universal`'s, as `hashCode` and `##` are hidden with `==`; a case class
// is still given its own, and a collection of Java's still calls it
def hashes(x: Any, s: String, pair: Pair): Int =
  Universal.hashCode(x) + Universal.hash(s) + Universal.hash(1.0)

def keyed(pair: Pair): Boolean =
  val set = new java.util.HashSet[Pair]
  set.add(pair)
  set.contains(Pair(pair.left, pair.right))

// a method of another shape is not the universal one
class Hashed:
  def hashCode(seed: Int): Int = seed
  def equals(that: Hashed): Boolean = true
  def use: Int = hashCode(1)
