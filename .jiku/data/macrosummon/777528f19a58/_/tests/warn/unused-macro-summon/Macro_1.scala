import scala.quoted.*

trait Backend
trait Dep
trait Other
trait Marker
trait Token

object backends:
  given chosen: Backend = new Backend {}
  given other: Other = new Other {}

object deps:
  given dep: Dep = new Dep {}
  given needy: Dep => Backend = new Backend {}

object markers:
  given fallback: Marker = new Marker {}

object Macros:
  def probeImpl(using Quotes): Expr[Boolean] = Expr(Expr.summon[Backend].isDefined)
  def fetchImpl(using Quotes): Expr[Backend] = Expr.summon[Backend].get

  def ignoringImpl(using Quotes): Expr[Boolean] =
    import quotes.reflect.*
    Implicits.searchIgnoring(TypeRepr.of[Backend])() match
      case _: ImplicitSearchSuccess => Expr(true)
      case _ => Expr(false)

  // finds a Backend, and then fails: its expansion is never used
  def failingImpl(using Quotes): Expr[Marker] =
    import quotes.reflect.*
    Expr.summon[Backend]
    report.errorAndAbort("no marker this way")

  def tokenImpl(using Quotes): Expr[Token] =
    Expr.summon[Backend].get
    '{ new Token {} }

inline def probe: Boolean = ${ Macros.probeImpl }
inline def fetch: Backend = ${ Macros.fetchImpl }
inline def ignoring: Boolean = ${ Macros.ignoringImpl }
transparent inline def probeT: Boolean = ${ Macros.probeImpl }
transparent inline def fetchT: Backend = ${ Macros.fetchImpl }

// the expansion of `probe` is folded away in that of `nested`
inline def nested: Boolean = probe && true
inline def chosenBy(inline first: Boolean): Int = inline if first then 1 else 2

object attempts:
  transparent inline given viaMacro: Marker = ${ Macros.failingImpl }

object tokens:
  transparent inline given viaBackend: Token = ${ Macros.tokenImpl }
  inline given later: Token = ${ Macros.tokenImpl }
