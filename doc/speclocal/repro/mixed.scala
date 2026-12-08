import scala.language.experimental.inlineTraits
import scala.language.experimental.specializedTraits
import scala.specialize.Specialized

trait Base[A]:
  def first: A

trait Other

inline trait Holder[A: Specialized](value: A) extends Base[A]:
  def first: A = value

inline def mixed[T: Specialized](x: T): Holder[T] = new Holder[T](x) with Other {}

@main def Mixed =
  println(mixed[Long](7L).first)
