import scala.quoted.*

class Kind[T <: AnyKind](val tpe: Type[T])

// In the lexical scope of the quotes below: the companion of `Kind` is not in the
// implicit scope of a `Type[T]`.
given witness: [T <: AnyKind] => (kind: Kind[T]) => Type[T] = kind.tpe

// The `Kind` here is defined inside the quote, at the next stage, so a witness
// derived from it cannot be evaluated before the quote.
def staged[T](using Quotes): Expr[Any] =
  '{ (kind: Kind[T]) => { given Kind[T] = kind; ${ '{ List.empty[T] } } } }
