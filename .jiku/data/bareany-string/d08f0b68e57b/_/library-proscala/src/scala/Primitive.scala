package scala

import java.nio.charset.Charset
import java.util.Locale
import java.util.stream.{IntStream, Stream}

import scala.annotation.{experimental, nowarn}

/** The members of `String` which `-Zbare-string` hides, for the code which does
 *  need them.
 *
 *  A `String` is Java's, and its members are Java's too: `charAt` and
 *  `substring` throw for an index which is out of range, `length` counts
 *  UTF-16 code units, `toLowerCase` depends on the default locale, `getBytes`
 *  on the default charset, and `split` and `replaceAll` take a regular
 *  expression where they seem to take a text. Under `-Zbare-string` none of
 *  them is found by a selection, `text.length`, and their names are free for
 *  extension methods. Each method here is inlined to the call it replaces, and
 *  each parameter is inline too, so that the argument is the receiver itself:
 *
 *  ```scala
 *  Primitive.charAt(text, 0)                // text.charAt(0)
 *  Primitive.substring(text, 1, 3)          // text.substring(1, 3)
 *  ```
 *
 *  These are the members which `String` has in Java 17. Its constructors, `+`
 *  and its static methods are not hidden; `equals`, `hashCode` and `toString`
 *  are universal members, hidden by `-Zbare-any` and `-Zbare-equality`, and
 *  reached through [[scala.Universal]].
 */
@experimental
object Primitive:

  /** `context.s(arguments*)`, which is what `s"..."` means without
   *  `-Zbare-string`: the parts of `context`, with their escapes processed, and
   *  between them each argument as its `toString` gives it.
   */
  inline def s(inline context: StringContext, inline arguments: Any*): String =
    context.s(arguments*)

  /** `context.raw(arguments*)`, which is what `raw"..."` means without
   *  `-Zbare-string`: as `s`, with the escapes in the parts left as they are.
   */
  inline def raw(inline context: StringContext, inline arguments: Any*): String =
    context.raw(arguments*)

  /** `context.f(arguments*)`, which is what `f"..."` means without
   *  `-Zbare-string`: as `s`, with each argument formatted by the specifier
   *  which follows it. Both `context` and the arguments must be written out
   *  where this is called, as the compiler checks each specifier against its
   *  argument.
   *
   *  Proscala's compiler puts the interpolator's own call in place of a call of
   *  each of the three, so that it makes the same code as the interpolated
   *  string did.
   */
  inline def f[A >: Any](inline context: StringContext, inline arguments: A*): String =
    compiletime.error("scala.Primitive.f is an interpolator which only Proscala's compiler expands")

  /** `value.length`: the number of UTF-16 code units in `value`. */
  inline def length(inline value: String): Int = value.length

  /** `value.isEmpty`: whether `value` has no characters. */
  inline def isEmpty(inline value: String): Boolean = value.isEmpty

  /** `value.isBlank`: whether `value` has nothing but white space. */
  inline def isBlank(inline value: String): Boolean = value.isBlank

  /** `value.charAt(index)`: the code unit at `index`, or an
   *  `IndexOutOfBoundsException`.
   */
  inline def charAt(inline value: String, inline index: Int): Char = value.charAt(index)

  /** `value.codePointAt(index)`: the code point which starts at `index`. */
  inline def codePointAt(inline value: String, inline index: Int): Int = value.codePointAt(index)

  /** `value.codePointBefore(index)`: the code point which ends before `index`. */
  inline def codePointBefore(inline value: String, inline index: Int): Int =
    value.codePointBefore(index)

  /** `value.codePointCount(start, end)`: the number of code points between the two indices. */
  inline def codePointCount(inline value: String, inline start: Int, inline end: Int): Int =
    value.codePointCount(start, end)

  /** `value.offsetByCodePoints(index, offset)`: the index `offset` code points from `index`. */
  inline def offsetByCodePoints(inline value: String, inline index: Int, inline offset: Int): Int =
    value.offsetByCodePoints(index, offset)

  /** `value.getChars(start, end, target, offset)`: copies the code units between
   *  the two indices into `target`, from `offset`.
   */
  inline def getChars
    ( inline value: String, inline start: Int, inline end: Int, inline target: Array[Char],
      inline offset: Int )
  :   Unit =
    value.getChars(start, end, target, offset)

  /** `value.toCharArray`: a new array of `value`'s code units. */
  inline def toCharArray(inline value: String): Array[Char] = value.toCharArray

  /** `value.getBytes`: `value` encoded in the default charset of the platform. */
  inline def getBytes(inline value: String): Array[Byte] = value.getBytes

  /** `value.getBytes(charset)`: `value` encoded in `charset`. */
  inline def getBytes(inline value: String, inline charset: Charset): Array[Byte] =
    value.getBytes(charset)

  /** `value.getBytes(charset)`: `value` encoded in the charset of that name, or
   *  an `UnsupportedEncodingException`.
   */
  inline def getBytes(inline value: String, inline charset: String): Array[Byte] =
    value.getBytes(charset)

  /** `value.getBytes(start, end, target, offset)`: the low byte of each code unit
   *  between the two indices, which Java deprecates.
   */
  @nowarn("cat=deprecation")
  inline def getBytes
    ( inline value: String, inline start: Int, inline end: Int, inline target: Array[Byte],
      inline offset: Int )
  :   Unit =
    value.getBytes(start, end, target, offset)

  /** `value.contentEquals(chars)`: whether `value` has the same code units as `chars`. */
  inline def contentEquals(inline value: String, inline chars: CharSequence): Boolean =
    value.contentEquals(chars)

  /** `value.contentEquals(buffer)`: whether `value` has the same code units as `buffer`. */
  inline def contentEquals(inline value: String, inline buffer: StringBuffer): Boolean =
    value.contentEquals(buffer)

  /** `value.equalsIgnoreCase(other)`: equality of the two, but for case. */
  inline def equalsIgnoreCase(inline value: String, inline other: String): Boolean =
    value.equalsIgnoreCase(other)

  /** `value.compareTo(other)`: the order of the two, by their code units. */
  inline def compareTo(inline value: String, inline other: String): Int = value.compareTo(other)

  /** `value.compareToIgnoreCase(other)`: the order of the two, but for case. */
  inline def compareToIgnoreCase(inline value: String, inline other: String): Int =
    value.compareToIgnoreCase(other)

  /** `value.regionMatches(offset, other, otherOffset, length)`: whether `length`
   *  code units of each, from its offset, are the same.
   */
  inline def regionMatches
    ( inline value: String, inline offset: Int, inline other: String, inline otherOffset: Int,
      inline length: Int )
  :   Boolean =
    value.regionMatches(offset, other, otherOffset, length)

  /** `value.regionMatches(ignoreCase, offset, other, otherOffset, length)`: as
   *  the other, but for case if `ignoreCase` is set.
   */
  inline def regionMatches
    ( inline value: String, inline ignoreCase: Boolean, inline offset: Int, inline other: String,
      inline otherOffset: Int, inline length: Int )
  :   Boolean =
    value.regionMatches(ignoreCase, offset, other, otherOffset, length)

  /** `value.startsWith(prefix)`: whether `value` begins with `prefix`. */
  inline def startsWith(inline value: String, inline prefix: String): Boolean =
    value.startsWith(prefix)

  /** `value.startsWith(prefix, offset)`: whether `prefix` is in `value` at `offset`. */
  inline def startsWith(inline value: String, inline prefix: String, inline offset: Int): Boolean =
    value.startsWith(prefix, offset)

  /** `value.endsWith(suffix)`: whether `value` ends with `suffix`. */
  inline def endsWith(inline value: String, inline suffix: String): Boolean =
    value.endsWith(suffix)

  /** `value.contains(chars)`: whether `chars` is somewhere in `value`. */
  inline def contains(inline value: String, inline chars: CharSequence): Boolean =
    value.contains(chars)

  /** `value.indexOf(char)`: the first index of the code point, or `-1`. */
  inline def indexOf(inline value: String, inline char: Int): Int = value.indexOf(char)

  /** `value.indexOf(char, from)`: the first index of the code point from `from`, or `-1`. */
  inline def indexOf(inline value: String, inline char: Int, inline from: Int): Int =
    value.indexOf(char, from)

  /** `value.indexOf(other)`: the first index at which `other` is in `value`, or `-1`. */
  inline def indexOf(inline value: String, inline other: String): Int = value.indexOf(other)

  /** `value.indexOf(other, from)`: the first index from `from` at which `other`
   *  is in `value`, or `-1`.
   */
  inline def indexOf(inline value: String, inline other: String, inline from: Int): Int =
    value.indexOf(other, from)

  /** `value.lastIndexOf(char)`: the last index of the code point, or `-1`. */
  inline def lastIndexOf(inline value: String, inline char: Int): Int = value.lastIndexOf(char)

  /** `value.lastIndexOf(char, from)`: the last index of the code point up to `from`, or `-1`. */
  inline def lastIndexOf(inline value: String, inline char: Int, inline from: Int): Int =
    value.lastIndexOf(char, from)

  /** `value.lastIndexOf(other)`: the last index at which `other` is in `value`, or `-1`. */
  inline def lastIndexOf(inline value: String, inline other: String): Int =
    value.lastIndexOf(other)

  /** `value.lastIndexOf(other, from)`: the last index up to `from` at which
   *  `other` is in `value`, or `-1`.
   */
  inline def lastIndexOf(inline value: String, inline other: String, inline from: Int): Int =
    value.lastIndexOf(other, from)

  /** `value.substring(start)`: `value` from `start`, or an `IndexOutOfBoundsException`. */
  inline def substring(inline value: String, inline start: Int): String = value.substring(start)

  /** `value.substring(start, end)`: `value` between the two indices, or an
   *  `IndexOutOfBoundsException`.
   */
  inline def substring(inline value: String, inline start: Int, inline end: Int): String =
    value.substring(start, end)

  /** `value.subSequence(start, end)`: as `substring`, as a `CharSequence`. */
  inline def subSequence(inline value: String, inline start: Int, inline end: Int): CharSequence =
    value.subSequence(start, end)

  /** `value.concat(other)`: `other` after `value`. */
  inline def concat(inline value: String, inline other: String): String = value.concat(other)

  /** `value.repeat(count)`: `value`, `count` times over. */
  inline def repeat(inline value: String, inline count: Int): String = value.repeat(count)

  /** `value.replace(from, to)`: `value` with each `from` replaced by `to`. */
  inline def replace(inline value: String, inline from: Char, inline to: Char): String =
    value.replace(from, to)

  /** `value.replace(from, to)`: `value` with each `from` replaced by `to`, neither
   *  of them a regular expression.
   */
  inline def replace(inline value: String, inline from: CharSequence, inline to: CharSequence)
  :   String =
    value.replace(from, to)

  /** `value.replaceFirst(regex, to)`: `value` with the first match of the regular
   *  expression replaced by `to`, in which `$` and `\` are not themselves.
   */
  inline def replaceFirst(inline value: String, inline regex: String, inline to: String): String =
    value.replaceFirst(regex, to)

  /** `value.replaceAll(regex, to)`: `value` with each match of the regular
   *  expression replaced by `to`, in which `$` and `\` are not themselves.
   */
  inline def replaceAll(inline value: String, inline regex: String, inline to: String): String =
    value.replaceAll(regex, to)

  /** `value.matches(regex)`: whether all of `value` matches the regular expression. */
  inline def matches(inline value: String, inline regex: String): Boolean = value.matches(regex)

  /** `value.split(regex)`: the parts of `value` between the matches of the regular
   *  expression, without the empty ones at the end.
   */
  inline def split(inline value: String, inline regex: String): Array[String] = value.split(regex)

  /** `value.split(regex, limit)`: as `split`, in at most `limit` parts if it is
   *  positive, and with the empty ones at the end if it is negative.
   */
  inline def split(inline value: String, inline regex: String, inline limit: Int): Array[String] =
    value.split(regex, limit)

  /** `value.toLowerCase`: `value` in lower case, by the rules of the default locale. */
  inline def toLowerCase(inline value: String): String = value.toLowerCase

  /** `value.toLowerCase(locale)`: `value` in lower case, by the rules of `locale`. */
  inline def toLowerCase(inline value: String, inline locale: Locale): String =
    value.toLowerCase(locale)

  /** `value.toUpperCase`: `value` in upper case, by the rules of the default locale. */
  inline def toUpperCase(inline value: String): String = value.toUpperCase

  /** `value.toUpperCase(locale)`: `value` in upper case, by the rules of `locale`. */
  inline def toUpperCase(inline value: String, inline locale: Locale): String =
    value.toUpperCase(locale)

  /** `value.trim`: `value` without the code units up to U+0020 at either end. */
  inline def trim(inline value: String): String = value.trim

  /** `value.strip`: `value` without the white space at either end. */
  inline def strip(inline value: String): String = value.strip

  /** `value.stripLeading`: `value` without the white space it begins with. */
  inline def stripLeading(inline value: String): String = value.stripLeading

  /** `value.stripTrailing`: `value` without the white space it ends with. */
  inline def stripTrailing(inline value: String): String = value.stripTrailing

  /** `value.stripIndent`: `value` without the indentation its lines share. */
  inline def stripIndent(inline value: String): String = value.stripIndent

  /** `value.indent(count)`: each line of `value` with `count` more spaces before
   *  it, or as many fewer, and a line feed after it.
   */
  inline def indent(inline value: String, inline count: Int): String = value.indent(count)

  /** `value.translateEscapes`: `value` with each escape sequence replaced by what
   *  it stands for, or an `IllegalArgumentException`.
   */
  inline def translateEscapes(inline value: String): String = value.translateEscapes

  /** `value.lines`: the lines of `value`, without their terminators. */
  inline def lines(inline value: String): Stream[String] = value.lines

  /** `value.chars`: the code units of `value`. */
  inline def chars(inline value: String): IntStream = value.chars

  /** `value.codePoints`: the code points of `value`. */
  inline def codePoints(inline value: String): IntStream = value.codePoints

  /** `value.formatted(arguments*)`: `value` as a format, with its specifiers
   *  replaced by the arguments, or an `IllegalFormatException`.
   */
  inline def formatted(inline value: String, arguments: Any*): String =
    value.formatted(arguments*)

  /** `value.transform(function)`: `function(value)`. */
  inline def transform[R](inline value: String, inline function: java.util.function.Function[? >: String, ? <: R]): R =
    value.transform(function)

  /** `value.intern`: the one string with `value`'s characters which the JVM keeps. */
  inline def intern(inline value: String): String = value.intern

  /** `value.describeConstable`: `value`, as the description of a constant which it is of itself. */
  inline def describeConstable(inline value: String): java.util.Optional[String] =
    value.describeConstable

  /** `value.resolveConstantDesc(lookup)`: `value`, as the constant which it describes. */
  inline def resolveConstantDesc(inline value: String, inline lookup: java.lang.invoke.MethodHandles.Lookup): String =
    value.resolveConstantDesc(lookup)

end Primitive
