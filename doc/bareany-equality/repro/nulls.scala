import scala.Universal

extension [Left](inline left: Left)
  transparent inline def ==[Right](inline right: Right): Boolean = Universal.equal(left, right)
  transparent inline def !=[Right](inline right: Right): Boolean = !Universal.equal(left, right)

// each test tells the compiler that `text` is not null where it is used
def length(text: String | Null): Int = if text == null then 0 else text.length
def size(text: String | Null): Int = if text != null then text.length else 0

inline def describe(inline n: Int): String = inline if n == 0 then "zero" else "other"

@main def Nulls(): Unit = println(s"${length(null)} ${size("four")} ${describe(0)} ${describe(1)}")
