def numbers(left: Int, right: Int): Boolean = left == right
def different(left: String, right: String): Boolean = left != right
def word(text: String, expected: String): Boolean = text match
  case `expected` => true
  case _ => false
