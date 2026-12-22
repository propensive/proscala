import scala.quoted.*

trait Backend
object backends:
  given chosen: Backend = new Backend {}

object Macros:
  // The macro only asks whether a `Backend` is in scope; the instance is not spliced.
  def probeImpl(using Quotes): Expr[Boolean] = Expr(Expr.summon[Backend].isDefined)
  // Here the instance found is spliced into the expansion.
  def fetchImpl(using Quotes): Expr[Backend] = Expr.summon[Backend].get

inline def probe: Boolean = ${Macros.probeImpl}
inline def fetch: Backend = ${Macros.fetchImpl}
