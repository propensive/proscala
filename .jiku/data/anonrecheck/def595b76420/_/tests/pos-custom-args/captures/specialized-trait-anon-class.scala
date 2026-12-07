//> using options -language:experimental.inlineTraits -language:experimental.specializedTraits
import scala.specialize.Specialized

object Lib:
  inline trait A[T: Specialized](val x: T):
    def foo: T = x

  class B extends A[Int](1)
  val anonymous = new A[Int](2) {}
