// What is the only value of its kind is matched as it was: this is a switch.
object Switch:
  def digit(n: Int): String = (n: @annotation.switch) match
    case 1 => "one"
    case 2 => "two"
    case 3 => "three"
    case _ => "many"
