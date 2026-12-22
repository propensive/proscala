object Probe:
  import backends.chosen
  val found: Boolean = probe

object Fetch:
  import backends.chosen
  val backend: Backend = fetch

object Ordinary:
  import backends.chosen
  val backend: Backend = summon[Backend]

object Inline:
  import backends.chosen
  val backend: Backend = compiletime.summonInline[Backend]
