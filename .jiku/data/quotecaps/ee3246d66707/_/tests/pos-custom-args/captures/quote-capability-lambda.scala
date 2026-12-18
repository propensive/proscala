// A quote's type is the typer's, and is given capture set variables like any
// other inferred type: read as it stands it would be pure, and a quoted lambda
// over a capability class would not have the type which is written for it.
import scala.quoted.*

trait Cap extends caps.Control

def m(using Quotes): Expr[Cap => Int] = '{ (c: Cap) => 1 }
def n(using Quotes): Expr[Cap => Int] = '{ c => 1 }
def o(using Quotes): Expr[(Int, Cap) -> Int] = '{ (i, c) => i }
def p(using Quotes): (Int, Expr[(Int, Cap) -> Int]) = (1, '{ (i, c) => i })
def q(f: Expr[Cap => Int])(using Quotes): Expr[Cap => Int] = '{ c => $f(c) + 1 }
