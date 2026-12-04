import scala.language.implicitConversions
import scala.quoted.*

// A library's own representation of a term, convertible to and from an `Expr`
class Term[T](val expr: Expr[T])

object Term:
  given fromExpr: [T] => Conversion[Expr[T], Term[T]] = Term(_)
  given toExpr: [T] => Conversion[Term[T], Expr[T]] = _.expr

object Macro:
  def twice(term: Term[Int])(using Quotes): Term[Int] = Term('{ ${term.expr} * 2 })

inline def twice(inline value: Int): Int = ${ Macro.twice('value) }
