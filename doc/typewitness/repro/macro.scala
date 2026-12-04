import scala.quoted.*

// A library's own representation of a type, from which a `Type` can be derived
class Kind[T <: AnyKind](val tpe: Type[T])

// In the lexical scope of the quotes below: the companion of `Kind` is not in the
// implicit scope of a `Type[T]`.
given witness: [T <: AnyKind] => (kind: Kind[T]) => Type[T] = kind.tpe

object Macro:
  def empty[T](using Kind[T], Quotes): Expr[List[T]] = '{ List.empty[T] }

  // one witness serves every mention of the type in the quote
  def pair[T](value: Expr[T])(using Kind[T], Quotes): Expr[(Option[T], List[T])] =
    '{ (Option[T]($value), List[T]($value)) }

  def emptyOf[T: Type](using Quotes): Expr[List[T]] = empty[T](using Kind(Type.of[T]))
  def pairOf[T: Type](value: Expr[T])(using Quotes): Expr[(Option[T], List[T])] =
    pair[T](value)(using Kind(Type.of[T]))

inline def empty[T]: List[T] = ${ Macro.emptyOf[T] }
inline def pair[T](inline value: T): (Option[T], List[T]) = ${ Macro.pairOf[T]('value) }
