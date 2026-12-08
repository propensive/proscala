package base

opaque type Text = String

object Text:
  def apply(text: String): Text = text
