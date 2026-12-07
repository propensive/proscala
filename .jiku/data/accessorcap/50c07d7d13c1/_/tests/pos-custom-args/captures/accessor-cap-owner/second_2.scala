//> using options -language:experimental.inlineTraits
package app

import bitlib.*

// Nothing in `tests.scala` refers to this.
object Second:
  def run(): Unit =
    val bits = Bits()
    bits.set(1)
    val frozen = Bits.freeze(bits)
    val hit = frozen.get(1)
