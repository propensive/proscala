//> using options -Wunused:imports

object Probe:
  import backends.chosen
  val found: Boolean = probe

object Unused:
  import backends.chosen // warn
  val x = 1

object WrongOne:
  import backends.other // warn
  val found: Boolean = probe

object Renamed:
  import backends.chosen as mine
  val found: Boolean = probe

object Wildcard:
  import backends.given
  val backend: Backend = fetch

object ByType:
  import backends.given Backend
  val backend: Backend = fetch

object Both:
  import deps.{dep, needy}
  val found: Boolean = probe

object Ignoring:
  import backends.chosen
  val found: Boolean = ignoring

object Transparent:
  import backends.chosen
  val found = probeT

object TransparentFetch:
  import backends.chosen
  val backend = fetchT

object Nested:
  import backends.chosen
  val found: Boolean = nested

object NestedArgument:
  import backends.chosen
  val found: Int = chosenBy(probe)

object ThroughGiven:
  import backends.chosen
  import tokens.viaBackend
  val token: Token = summon[Token]

object ThroughLaterGiven:
  import backends.chosen
  import tokens.later
  val token: Token = summon[Token]

class Private:
  private given mine: Backend = new Backend {}
  val found: Boolean = probe

class Local:
  def f: Boolean =
    given mine: Backend = new Backend {}
    probe

// the macro of `viaMacro` finds `chosen`, and fails: nothing used it
object Discarded:
  import backends.chosen // warn
  import attempts.viaMacro // warn
  import markers.fallback
  val marker: Marker = summon[Marker]
