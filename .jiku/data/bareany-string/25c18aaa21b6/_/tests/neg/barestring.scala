//> using options -Zbare-string -experimental

def test(text: String, maybe: String | Null) =
  text.length // error
  text.charAt(0) // error
  text.substring(1) // error
  text.isEmpty // error
  text.split(",") // error
  "literal".trim // error
  val f: Int => Char = text.charAt // error

  // `Predef`'s views of a `String` as a collection do not stand in for them
  text(0) // error
  text.head // error
  text.toInt // error
  text.map(_.toUpper) // error
  """|margin""".stripMargin // error
  val chars: Seq[Char] = text // error

  // whatever the type through which the `String` is seen
  val single: "abc" = "abc"
  single.length // error
  if maybe != null then maybe.length // error

  import text.length as size
  size // error

def bounded[T <: String](value: T): Int = value.length // error

// an extension method is not an override: the others of the name stay hidden
extension (text: String) def indexOf(other: String): Option[Int] = None

def overloads(text: String) =
  text.indexOf("x")
  text.indexOf('x', 3) // error

// nor are `StringContext`'s interpolators found, in an expression or a pattern
def interpolators(text: String, count: Int) =
  s"$text!" // error
  raw"$text\n" // error
  f"$text%10s and $count%5d" // error
  StringContext("a", "b").s(text) // error
  text match
    case s"prefix-$rest" => rest // error
    case _               => text
