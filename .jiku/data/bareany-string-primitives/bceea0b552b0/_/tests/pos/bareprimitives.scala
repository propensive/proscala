//> using options -Zbare-primitives -experimental

// The names of the primitive classes' members are free for extension methods,
// which reach the operations they replace through `scala.Primitive`
extension (left: Int)
  transparent inline infix def +(inline right: Int): Int = Primitive.+(left, right)
  transparent inline infix def <(inline right: Int): Boolean = Primitive.<(left, right)
  transparent inline def unary_- : Int = Primitive.negative(left)
  inline def toLong: Long = Primitive.toLong(left)

  // division which cannot throw
  infix def /(right: Int): Option[Int] =
    if right == 0 then None else Some(Primitive./(left, right))

  // and a name which `Int`'s companion has an extension method for
  def abs: Option[Int] = if left == Int.MinValue then None else Some(if left < 0 then -left else left)

def extensions(a: Int, b: Int) =
  val sum: Int = a + b
  val quotient: Option[Int] = a / b
  val less: Boolean = a < b
  val negated: Int = -a
  val long: Long = a.toLong
  val absolute: Option[Int] = a.abs
  var count = 0
  count += 1

// A constant is folded through a transparent inline method, as the operation's would be
def constants =
  val three: 3 = 1 + 2
  val less: true = 1 < 2
  val minus: -1 = -(1)

// The operations themselves, of whichever classes the operands are
def operations(a: Int, b: Long, c: Char, d: Double, f: Float, s: Short, y: Byte, p: Boolean) =
  val sum: Long = Primitive.+(a, b)
  val product: Double = Primitive.*(a, d)
  val next: Int = Primitive.+(c, 1)
  val short: Int = Primitive.-(s, y)
  val float: Float = Primitive./(f, a)
  val remainder: Long = Primitive.%(b, a)
  val shifted: Long = Primitive.<<(b, a)
  val unsigned: Int = Primitive.>>>(a, 3)
  val signed: Int = Primitive.>>(a, 3L)
  val masked: Int = Primitive.&(a, 0xff)
  val either: Boolean = Primitive.|(p, p)
  val one: Boolean = Primitive.^(p, p)
  val compared: Boolean = Primitive.>=(d, a)
  val positive: Int = Primitive.positive(y)
  val negative: Double = Primitive.negative(d)
  val complement: Long = Primitive.complement(b)
  val byte: Byte = Primitive.toByte(a)
  val char: Char = Primitive.toChar(a)
  val int: Int = Primitive.toInt(d)
  val double: Double = Primitive.toDouble(b)
  val folded: 6L = Primitive.*(2, 3L)
  val converted: 7L = Primitive.toLong(7)

// What is not hidden: equality, which is `-Zbare-equality`'s to hide; `&&`, `||`
// and `!`; a literal's sign; the widening of a number to a wider class; and
// the conversion of a value to its box where the box is expected
def kept(a: Int, p: Boolean, q: Boolean, text: String | Null) =
  val same: Boolean = a == 3 || a != 4
  val both: Boolean = p && !q
  val literal: Int = -1
  val wide: Long = a
  val wider: Double = a
  val branches: Double = if p then 1 else 2.0
  val boxed: java.lang.Integer = a
  val hash: Int = a.hashCode
  val string: String = a.toString

// The code which the compiler writes is as before
enum Level:
  case Low, High

case class Point(x: Int, y: Int)

def written(level: Level, point: Point) =
  val ordinal: Int = level.ordinal
  val again: Level = Level.fromOrdinal(ordinal)
  val copied: Point = point.copy(x = 1)
  val matched: Int = ordinal match
    case 0 => 1
    case n if n == 1 => 2
    case _ => 3
  val array = Array(1, 2, 3)
  val first: Int = array(0)
  val tuple = (1, 2.0)
  val second: Double = tuple(1)
