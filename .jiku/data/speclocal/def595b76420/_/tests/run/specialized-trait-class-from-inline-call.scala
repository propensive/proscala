//> using options -experimental
import scala.language.experimental.inlineTraits
import scala.language.experimental.specializedTraits
import scala.specialize.Specialized

trait Base[A]:
  def first: A

trait Other

inline trait Holder[A: Specialized](value: A) extends Base[A]:
  def first: A = value

inline def local[T: Specialized](x: T): Holder[T] =
  class Local extends Holder[T](x)
  new Local

inline def members[T: Specialized](x: T): Holder[T] = new Holder[T](x) { def extra = 1 }
inline def mixed[T: Specialized](x: T): Holder[T] = new Holder[T](x) with Other {}
inline def nested[T: Specialized](x: T): Holder[T] = local[T](x)

@main def Test =
  println(local[Int](1).first)
  println(members[Long](2L).first)
  println(mixed[Double](3.5).first)
  println(nested[Int](4).first)
  println(local("five").first)
  println(local[Int](6).getClass.getMethod("first").getReturnType)
