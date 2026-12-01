object Test:
  val asTerm = q"(abc" // error

  def aborted(text: String): Int = text match
    case q"(abc" => 1 // error
    case _       => 2

  def reported(text: String): Int = text match
    case q"[abc" => 1 // error
    case _       => 2

  // an extension method which cannot be applied is still "not a member"
  def unapplied(text: String): Int = text match
    case z"abc" => 1 // error
    case _      => 2
