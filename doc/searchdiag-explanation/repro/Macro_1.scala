import scala.quoted.*
import scala.annotation.internal.explanation

object Macros:
  transparent inline def explanation[T]: T = ${explanationImpl[T]}

  def explanationImpl[T: Type](using Quotes): Expr[T] =
    quotes.reflect.report.errorAndAbort("CUSTOM EXPLANATION: " + Type.show[T])

  transparent inline def anything[T]: T = ${anythingImpl[T]}

  def anythingImpl[T: Type](using Quotes): Expr[T] = '{ null.asInstanceOf[T] }

object Givens:
  @explanation
  transparent inline given explain: [T] => T = Macros.explanation[T]

// Two givens which would each succeed for any type, and so be ambiguous in every
// search, if either were a candidate in one.
object Anything:
  @explanation
  transparent inline given first: [T] => T = Macros.anything[T]

  @explanation
  transparent inline given second: [T] => T = Macros.anything[T]
