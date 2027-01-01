//> using options -Zbare-string -experimental

import scala.language.implicitConversions

// The names of `String`'s members are free for extension methods
extension (text: String)
  def length: Int = Primitive.codePointCount(text, 0, Primitive.length(text))

  def charAt(index: Int): Option[Char] =
    if index >= 0 && index < Primitive.length(text) then Some(Primitive.charAt(text, index))
    else None

  def apply(index: Int): Option[Char] = text.charAt(index)
  def trim: String = Primitive.strip(text)
  def head: Option[Char] = text.charAt(0)

def extensions(text: String, maybe: String | Null) =
  val length: Int = text.length
  val char: Option[Char] = text.charAt(0)
  val first: Option[Char] = text(0)
  val head: Option[Char] = text.head
  val trimmed: String = " literal ".trim
  val single: "abc" = "abc"
  val three: Int = single.length
  val some: Int = if maybe != null then maybe.length else 0

def bounded[T <: String](value: T): Int = value.length

// The escape hatch reaches the hidden members
def hatch(text: String) =
  val length: Int = Primitive.length(text)
  val char: Char = Primitive.charAt(text, 0)
  val part: String = Primitive.substring(text, 1, 2)
  val parts: Array[String] = Primitive.split(text, ",")
  val lower: String = Primitive.toLowerCase(text, java.util.Locale.ROOT)
  val bytes: Array[Byte] = Primitive.getBytes(text, java.nio.charset.StandardCharsets.UTF_8)
  val index: Int = Primitive.indexOf(text, 'x')
  val index2: Int = Primitive.indexOf(text, "x", 1)
  val formatted: String = Primitive.formatted("%s is %d", text, 1)

// What is not hidden: the constructors, `+`, the static methods, and the
// universal members, which are `-Zbare-any`'s and `-Zbare-equality`'s to hide
def kept(text: String) =
  val joined: String = text + "!" + 1
  val made: String = new String(Array('a', 'b'))
  val applied: String = String("abc")
  val number: String = String.valueOf(1)
  val interpolated: String = s"$text!"
  val same: Boolean = text == "x" || text.equals("x")
  val hash: Int = text.hashCode
  val string: String = text.toString
  val matched: Int = text match
    case "one" => 1
    case _     => 0

// A `String` seen as a `CharSequence` has that type's members
def upcast(text: String) =
  val chars: CharSequence = text
  val length: Int = chars.length

// A conversion from `String` may provide a member of the name which is hidden
class Padded(val text: String):
  def strip: Padded = this

given Conversion[String, Padded] = Padded(_)

def converted(text: String) =
  val padded: Padded = text.strip

// The code which the compiler writes, and which a macro or an inline method of
// a library expands to, is as before
enum Colour:
  case Red, Green

case class Name(first: String, last: String) derives CanEqual

def written(text: String, name: Name) =
  val colour: Colour = Colour.valueOf("Red")
  val padded: String = f"$text%10s and ${name.first}%s"
  val raw: String = raw"$text\n"
  val rest: String = text match
    case s"prefix-$rest" => rest
    case _               => text
  val copied: Name = name.copy(last = text)
  val label: String = compiletime.constValue["label"]
