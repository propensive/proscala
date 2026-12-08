import scala.language.experimental.inlineTraits
import scala.language.experimental.specializedTraits
import scala.specialize.Specialized

abstract class Base[A]:
  def first: A

inline trait Holder[A: Specialized](value: A) extends Base[A]:
  def first: A = value

final class IntHolder extends Holder[Int](1)

@main def Test =
  val holder = IntHolder()
  val base: Base[Int] = holder
  println(s"${base.first} ${classOf[IntHolder].getMethod("first").getReturnType}")
