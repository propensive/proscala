import scala.language.implicitConversions

object Test:
  import Scoped.w

  // The extension method's macro rejects the literal, but the conversion still gives
  // `w` a meaning: the macro's error must not be reported.
  def fallback(text: String): Int = text match
    case w"(abc" => 1
    case _       => 2
