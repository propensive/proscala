import scala.language.experimental.inlineTraits
import scala.language.experimental.specializedTraits
import scala.language.experimental.captureChecking
import scala.specialize.Specialized

object Vectors:
  inline trait Vec[T: Specialized](val x: T):
    def head: T = x

  // The form a library has to use to offer a specialized trait through a
  // constructor method: the anonymous class is made where `make` is called.
  inline def make[T: Specialized](x: T): Vec[T] = new Vec[T](x) {}

@main def Test(): Unit =
  val vec = Vectors.make[Int](3)
  println(s"${vec.head} ${vec.getClass.getName}")
