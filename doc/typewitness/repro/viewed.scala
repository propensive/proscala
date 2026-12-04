import scala.language.implicitConversions
import scala.quoted.*

// A library's own representation of a type, which converts to a `Type`. The conversion is in
// its companion, where no search for a `Type[T]` looks.
class Sort[T <: AnyKind](val tpe: Type[T])

object Sort:
  given asType: [T <: AnyKind] => Conversion[Sort[T], Type[T]] = _.tpe

object Conversions:
  def empty[T](using Sort[T], Quotes): Expr[List[T]] = '{ List.empty[T] }
  def emptyOf[T: Type](using Quotes): Expr[List[T]] = empty[T](using Sort(Type.of[T]))

inline def converted[T]: List[T] = ${ Conversions.emptyOf[T] }
