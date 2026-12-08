def numbers(left: Int, right: Int): Boolean = left == right
def different(left: String, right: String): Boolean = left != right
def word(text: String): Boolean = text match
  case "two" => true
  case _ => false
