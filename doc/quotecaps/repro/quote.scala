import language.experimental.captureChecking
import scala.quoted.*

trait Cap extends caps.Control

def m(using Quotes): Expr[Cap => Int] = '{ (c: Cap) => 1 }
def n(using Quotes): Expr[(Int, Cap) -> Int] = '{ (i, c) => i }
