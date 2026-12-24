package app

object Plain:
  def text[T](value: T): String = value.toString
