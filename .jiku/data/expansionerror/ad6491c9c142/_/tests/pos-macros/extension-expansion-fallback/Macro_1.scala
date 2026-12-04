import scala.quoted.*

object Macro:
  def check(context: Expr[StringContext])(using Quotes): Expr[Any] =
    val text = context.valueOrAbort.parts.head
    if text.contains("(") then quotes.reflect.report.errorAndAbort(s"the pattern $text is not valid")
    '{Matcher(${Expr(text)})}

class Matcher(text: String):
  def unapply(scrutinee: String): Boolean = scrutinee == text

// `w` through a conversion: the meaning a selection has when the extension method's
// expansion fails
class Words(context: StringContext):
  def w: Matcher = Matcher(context.parts.head)

given Conversion[StringContext, Words] = Words(_)

object Scoped:
  extension (inline context: StringContext)
    transparent inline def w: Any = ${Macro.check('context)}
