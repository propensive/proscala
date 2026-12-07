//> using options -language:experimental.inlineTraits
package app

import bitlib.*

object Tests extends Suite:
  def run(): Unit =
    test("a filter starts empty"):
      val bits = Bits()
      bits.get(0)

    test("a frozen filter keeps its bits"):
      val bits = Bits()
      bits.set(1)
      val frozen = Bits.freeze(bits)
      frozen.get(1)
