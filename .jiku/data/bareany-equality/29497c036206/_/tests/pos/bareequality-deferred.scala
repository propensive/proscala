//> using options -Zbare-equality -Yexplicit-nulls -experimental

import scala.Universal
import scala.quoted.*

extension [L](inline left: L)
  transparent inline def ==[R](inline right: R): Boolean = Universal.equal(left, right)
  transparent inline def !=[R](inline right: R): Boolean = !Universal.equal(left, right)

// where inlining is put off, in the body of an inline method and in a quote, the
// comparison is still a call, and tells what it will when it is inlined
inline def direct(x: String | Null): String = if Universal.equal(x, null) then "" else x
inline def negated(x: String | Null): String = if !Universal.equal(x, null) then x else ""
inline def viaInline(x: String | Null): String = if x == null then "" else x
inline def viaNot(x: String | Null): String = if x != null then x else ""
inline def flipped(x: String | Null): String = if null == x then "" else x
inline def both(x: String | Null, y: String | Null): Int =
  if x != null && y != null then x.length + y.length else 0

def use(s: String | Null): String =
  direct(s) + negated(s) + viaInline(s) + viaNot(s) + flipped(s) + both(s, s)

def quoted(using Quotes): Expr[Int] =
  '{
    val text: String | Null = System.getProperty("text")
    val other: String | Null = System.getProperty("other")
    if Universal.equal(other, null) then 0
    else if text != null && text.length > 0 then text.length + other.length
    else 0
  }

// an `==` for null alone, of which the other operand is not a type parameter's
object Nullable:
  extension [value](inline left: value | Null)
    transparent inline def ==(inline right: Null): Boolean = Universal.equal(left, null)
    transparent inline def !=(inline right: Null): Boolean = !(left == null)

  inline def apply[value](value: value | Null): Option[value] =
    if value == null then None else Some(value)

  inline def orElse(value: String | Null, inline default: String): String =
    if value != null then value else default

  def use(s: String | Null): Option[String] = apply(s).map(_ + orElse(s, ""))

// one which asks for evidence
trait Nullity[-T]
given Nullity[String | Null] = new Nullity[String | Null] {}

object Evident:
  extension [L](inline left: L)
    transparent inline def ==(inline right: Null)(using Nullity[L]): Boolean = Universal.equal(left, right)

  inline def length(x: String | Null): Int = if x == null then 0 else x.length
  def use(s: String | Null): Int = length(s)
