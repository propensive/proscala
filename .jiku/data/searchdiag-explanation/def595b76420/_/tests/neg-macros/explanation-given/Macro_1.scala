import scala.quoted.*
import scala.annotation.internal.explanation

object Macros:
  transparent inline def explanation[T]: T = ${explanationImpl[T]}

  def explanationImpl[T: Type](using Quotes): Expr[T] =
    quotes.reflect.report.errorAndAbort("CUSTOM EXPLANATION: " + Type.show[T])

object Givens:
  @explanation
  transparent inline given explain: [T] => T = Macros.explanation[T]
