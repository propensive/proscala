import scala.reflect.TypeTest

trait Tests:
  type B

  given test: TypeTest[Int, B]:
    def unapply(value: Int): Option[value.type & B] = None

  type M[U <: Int] = U match
    case B => String

  def m(t: Int): M[Int] = t match
    case _: B => "hello"
