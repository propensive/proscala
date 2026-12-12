import defs.*

// `Sealed` has no `Spreadable` instance: it is no sequence, with the flag or without.
object Elements:
  def unapplySeq(text: String): Sealed[String] = Sealed(text.split('.').toList)

def first(text: String): String = text match
  case Elements(head, _*) => head
