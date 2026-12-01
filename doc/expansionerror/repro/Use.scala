object Use:
  val asTerm = q"(abc"

  def asPattern(text: String): Int = text match
    case q"(abc" => 1
    case _       => 2
