import scala.Universal

// Evidence that a `Left` may be compared with a `Right`, and how.
trait Comparable[-Left, -Right]:
  def same(left: Left, right: Right): Boolean

object Comparable:
  given Comparable[Int, Int] = (left, right) => Universal.equal(left, right)
  given Comparable[String, String] = (left, right) => Universal.equal(left, right)
  // text is compared without regard to case
  given Comparable[Name, Name] = (left, right) => left.text.equalsIgnoreCase(right.text)

extension [Left](left: Left)
  def ==[Right](right: Right)(using comparable: Comparable[Left, Right]): Boolean =
    comparable.same(left, right)

  def !=[Right](right: Right)(using comparable: Comparable[Left, Right]): Boolean =
    !comparable.same(left, right)

final class Name(val text: String)

@main def Test(): Unit =
  val number = 1 + 1 == 2
  val text = "two" != "three"
  val name = Name("Two") == Name("two")
  println(s"$number $text $name ${word("two")}")

// a pattern which is a stable identifier is checked with the extension method
def word(text: String): Boolean =
  val two = "two"

  text match
    case `two` => true
    case _ => false
