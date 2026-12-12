//> using options -Zspreadable-varargs -experimental

import scala.quoted.*

def sum(xs: Int*): Int = xs.sum

object Macros:
  // Makes `sum(a, b, c)` from a repeated argument which is spread, and reads the
  // call back: its argument is the repeated literal, as for a splice of a `Seq`.
  def build(xs: Expr[Seq[Int]])(using Quotes): Expr[Int] =
    import quotes.reflect.*
    val Varargs(elems) = xs: @unchecked
    val rep: Expr[Rep[Int]] = Rep.of(elems)
    val call: Expr[Int] = '{ sum(${rep}*) }

    def argument(term: Term): Term = term match
      case Inlined(_, _, body) => argument(body)
      case Apply(_, List(arg)) => arg
      case _ => report.errorAndAbort(s"not a call: ${term.show(using Printer.TreeStructure)}")

    argument(call.asTerm).asExpr match
      case '{ $args: Seq[Int] } =>
        args match
          case Varargs(read) if read.length == elems.length => call
          case _ =>
            report.errorAndAbort(s"no repeated literal: ${args.asTerm.show(using Printer.TreeStructure)}")
      case arg => report.errorAndAbort(s"no sequence: ${arg.show}")

inline def built(inline xs: Int*): Int = ${ Macros.build('xs) }
