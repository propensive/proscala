// A second module, which does not see the first, and asks on another line

object B:
  def other: Int = 1

  val cell: Any = new Cell[Char, Float] {}
