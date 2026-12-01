import scala.quoted.*

object Macro:
  def check(context: Expr[StringContext])(using Quotes): Expr[Any] =
    import quotes.reflect.*
    val text = context.valueOrAbort.parts.head
    if text.contains("(") then report.errorAndAbort(s"the pattern $text is not valid: a group was not closed")
    if text.contains("[") then report.error(s"the pattern $text is not valid: a class was not closed")
    '{Matcher(${Expr(text)})}

class Matcher(text: String):
  def unapply(scrutinee: String): Boolean = scrutinee == text

extension (inline context: StringContext)
  transparent inline def q: Any = ${Macro.check('context)}

extension (context: StringContext)
  def z(using DummyImplicit, Int): Matcher = Matcher(context.parts.head)
