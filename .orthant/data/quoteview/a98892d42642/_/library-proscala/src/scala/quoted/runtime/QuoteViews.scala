package scala.quoted.runtime

import scala.annotation.experimental
import scala.quoted.{Expr, Type}

/** The extractor through which a quote pattern `'{..}` matches a scrutinee which
 *  is not an `Expr`, but converts to one.
 *
 *  A quote pattern matches a `scala.quoted.Expr`. Where the scrutinee has another
 *  type `S`, and a given `Conversion[S, Expr[T]]` is in scope, the compiler types
 *  the pattern as `ExprView('{..})`: the scrutinee is converted, and the pattern
 *  matches the result.
 *
 *  ```scala
 *  given Conversion[Term, Expr[Int]] = _.expr
 *
 *  def swap(term: Term)(using Quotes): Expr[Int] = term match
 *    case '{ ($left: Int) + ($right: Int) } => '{ $right + $left }
 *  ```
 */
@experimental
object ExprView:
  def unapply[S, T](scrutinee: S)(using conversion: Conversion[S, Expr[T]]): Some[Expr[T]] =
    Some(conversion(scrutinee))

/** The extractor through which a type quote pattern `'[..]` matches a scrutinee
 *  which is not a `Type`, but converts to one; see [[ExprView]].
 */
@experimental
object TypeView:
  def unapply[S, T <: AnyKind](scrutinee: S)(using conversion: Conversion[S, Type[T]]): Some[Type[T]] =
    Some(conversion(scrutinee))
