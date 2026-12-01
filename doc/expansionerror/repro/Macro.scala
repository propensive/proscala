import scala.quoted.*

object Macro:
  def check(context: Expr[StringContext])(using Quotes): Expr[Any] =
    val text = context.valueOrAbort.parts.head
    if text.contains("(") then quotes.reflect.report.errorAndAbort(s"the pattern $text is not valid: a group was not closed")
    '{Matcher(${Expr(text)})}

class Matcher(text: String):
  def unapply(scrutinee: String): Boolean = scrutinee == text

extension (inline context: StringContext)
  transparent inline def q: Any = ${Macro.check('context)}
