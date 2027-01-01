//> using options -Zbare-primitives -experimental

def numbers(a: Int, b: Long, d: Double, f: Float, s: Short, y: Byte, c: Char, p: Boolean) =
  a + 1 // error
  a - a // error
  b * 2L // error
  d / 2.0 // error
  f % 2 // error
  a < 3 // error
  d >= a // error
  a << 2 // error
  a & 1 // error
  p | p // error
  p ^ p // error
  -a // error
  +s // error
  ~b // error
  a.toLong // error
  d.toInt // error
  c.toInt // error
  y.toChar // error
  1 + 2 // error
  var count = 0
  count += 1 // error
  val add: Int => Int = a.+ // error

  // neither `Predef`'s views of a primitive value nor its companion's
  // extension methods and conversions stand in for the members
  a.abs // error
  a max 3 // error
  0 until a // error
  c.isDigit // error
  d.isNaN // error
  a.compareTo(3) // error
  a.longValue // error

  import a.toDouble as double
  double // error

def bounded[T <: Int](value: T): Int = value + 1 // error

// `scala.Primitive` has only the operations which the classes of its operands have
def operations(a: Int, p: Boolean, any: AnyVal) =
  Primitive.+(a, p) // error
  Primitive.<<(a, 1.0) // error
  Primitive.negative(p) // error
  Primitive.toInt(any) // error
  Primitive.toInt(()) // error
