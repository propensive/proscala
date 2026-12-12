//> using options -Zspreadable-varargs -experimental

import scala.quoted.*

// a repeated argument, as a term whose type is no `Seq`
opaque type Rep[+T] = Seq[T]

object Rep:
  given [T] => (Spreadable[Rep[T]] { type Out = Seq[T] }) =
    new Spreadable[Rep[T]]:
      type Out = Seq[T]
      def spread(value: Rep[T]): Seq[T] = value

  def of[T: Type](elems: Seq[Expr[T]])(using Quotes): Expr[Rep[T]] = Varargs(elems)
