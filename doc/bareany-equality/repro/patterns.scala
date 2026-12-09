import scala.Universal

// Evidence for one type only: nothing may be compared but two `Name`s.
trait Comparable[-Left, -Right]:
  def same(left: Left, right: Right): Boolean

final class Name(val text: String)

object Comparable:
  given Comparable[Name, Name] = (left, right) => left.text.equalsIgnoreCase(right.text)

extension [Left](left: Left)
  def ==[Right](right: Right)(using comparable: Comparable[Left, Right]): Boolean =
    comparable.same(left, right)

enum Colour:
  case Red, Green

object Lone

final val Three = 3

// None of these patterns needs evidence, of `Any` or of anything else: each is
// a literal, a constant, an object or an enum case.
def describe(value: Any): String = value match
  case 1 => "one"
  case Three => "three"
  case "two" => "two"
  case null => "null"
  case None => "none"
  case Lone => "lone"
  case Colour.Red => "red"
  case _ => "other"

@main def Patterns(): Unit =
  val all = List(1, 3, "two", null, None, Lone, Colour.Red, Colour.Green)
  println(all.map(describe).mkString(" "))
