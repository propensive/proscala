import scala.language.experimental.captureChecking
import scala.language.experimental.separationChecking
import scala.caps

class Bits[element](private val words: Array[Long]^) extends caps.Mutable:
  update def add(value: element): Unit = words(0) = 1L   // names the class's type parameter
  update def set(index: Int): Unit = words(index) = 1L   // does not

object Bits:
  def apply[element](): Bits[element]^ = new Bits(new Array[Long](8))

  def freeze[element](consume bits: Bits[element]^): Bits[element]^{} =
    caps.unsafe.unsafeAssumePure(bits)

def test(): Unit =
  val bits = Bits[String]()
  val frozen = Bits.freeze(bits)
  frozen.set(1)    // rejected, as it should be
  frozen.add("")   // accepted without the patch
