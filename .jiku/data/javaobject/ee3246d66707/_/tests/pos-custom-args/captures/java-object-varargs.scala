// A value type conforms to Java's `Object`, which is `Any` to the type checker. The element
// type of the sequence passed to a Java varargs parameter is inferred, and was given a
// capture set variable over `Object` itself, which no value type conforms to.
object Test:
  def hex(byte: Byte): String = String.format("%02x", byte)
  def decimal(int: Int, long: Long): String = String.format("%d %d", int, long)

  opaque type Bits <: AnyVal = Byte

  extension (bits: Bits)
    inline def render: String = String.format("%02x", bits)
