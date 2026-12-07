//> using options -language:experimental.inlineTraits -language:experimental.specializedTraits
import scala.specialize.Specialized

object Vectors:
  inline trait Vec[T: Specialized](val x: T):
    def head: T = x

  // The form a library has to use to offer a specialized trait through a
  // constructor method: the anonymous class is made where `make` is called.
  inline def make[T: Specialized](x: T): Vec[T] = new Vec[T](x) {}

def test(): Unit =
  val vec = Vectors.make[Int](3)
  println(s"${vec.head} ${vec.getClass.getName}")
