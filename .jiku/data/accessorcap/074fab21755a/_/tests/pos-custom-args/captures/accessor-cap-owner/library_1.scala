//> using options -language:experimental.inlineTraits
package bitlib

import scala.caps

// A mutable class whose state is a constructor parameter, as `BloomFilter` has it.
class Bits(private val words: Array[Long]^) extends caps.Mutable:
  update def set(index: Int): Unit = words(index) = 1L
  def get(index: Int): Boolean = words(index) != 0L

object Bits:
  def apply(): Bits^ = new Bits(new Array[Long](8))
  def freeze(consume bits: Bits^): Bits^{} = caps.unsafe.unsafeAssumePure(bits)

// A test framework in miniature: `test("name"): body`.
class Harness
case class Test[+result](id: Id, action: Harness => result)

class Id:
  def apply[result](context: Harness ?=> result): Test[result]^{context} =
    Test[result](this, context(using _))

def test(name: String): Id = Id()

abstract class Suite:
  def run(): Unit
