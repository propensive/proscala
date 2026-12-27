// A match whose cases are those of a match type, where the type test of a pattern is an
// instance of a class of its own. As tests/pos/i19692.scala, which has it as a parameter.

import scala.reflect.TypeTest

trait Tests:
  type B

  given test: TypeTest[Int, B]:
    def unapply(value: Int): Option[value.type & B] = None

  type M[U <: Int] = U match
    case B => String

  def m(t: Int): M[Int] = t match
    case _: B => "hello"
