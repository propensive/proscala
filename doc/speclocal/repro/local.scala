import scala.language.experimental.inlineTraits
import scala.language.experimental.specializedTraits
import scala.specialize.Specialized

trait Base[A]:
  def first: A

inline trait Holder[A: Specialized](value: A) extends Base[A]:
  def first: A = value

inline def local[T: Specialized](x: T): Holder[T] =
  class Local extends Holder[T](x)
  new Local

@main def Test =
  println(local[Int](9).first)
