import scala.language.implicitConversions
import scala.quoted.*

// A library's own representation of a term, convertible to an `Expr`
class Term[T](val expr: Expr[T])

object Term:
  given toExpr: [T] => Conversion[Term[T], Expr[T]] = _.expr

// ...and of a type, convertible to a `Type`
class Kind[T <: AnyKind](val tpe: Type[T])

object Kind:
  given toType: [T <: AnyKind] => Conversion[Kind[T], Type[T]] = _.tpe

object Macro:
  def swap(expr: Expr[Int])(using Quotes): Expr[Int] = Term(expr) match
    case '{ ($left: Int) - ($right: Int) } => '{ $right - $left }
    case _                                 => expr

  def element[T: Type](using Quotes): Expr[String] = Kind(Type.of[T]) match
    case '[List[element]] => Expr(Type.show[element])
    case _                => Expr("not a list")

inline def swap(inline value: Int): Int = ${ Macro.swap('value) }
inline def element[T]: String = ${ Macro.element[T] }
