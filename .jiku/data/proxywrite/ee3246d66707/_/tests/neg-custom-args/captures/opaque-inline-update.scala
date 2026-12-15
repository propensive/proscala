import scala.language.experimental.captureChecking
import scala.language.experimental.separationChecking

object p:
  object Arr:
    def allocate[element](size: Int): Arr[element]^ =
      new scala.Array[AnyRef](size).asInstanceOf[scala.Array[element]]

    extension [element](inline buffer: Arr[element]^)
      transparent inline def update(index: Int, value: element): Unit = buffer(index) = value

    extension [element](inline buffer: Arr[element]^{})
      // The body of an inline method is checked where it is written (upstream #27643)
      transparent inline def put(index: Int, value: element): Unit = buffer(index) = value // error

  opaque type Arr[element] = scala.Array[element]

def test(): Unit =
  val arr: p.Arr[String]^ = p.Arr.allocate[String](3)
  arr(1) = ""
  val frozen: p.Arr[String]^{} = caps.unsafe.unsafeAssumePure(arr)
  frozen.put(1, "")
  frozen(1) = "" // error
