import scala.language.experimental.inlineTraits
import scala.language.experimental.specializedTraits
import scala.language.experimental.captureChecking
import scala.specialize.Specialized

object Lib:
  inline trait A[T: Specialized](val x: T):
    def foo: T = x

  class B extends A[Int](1)
  val anonymous = new A[Int](2) {}
