object Use:
  val cell: Any = new Cell[Char, Float] {}   // the library has this specialization
  val other: Any = new Cell[Int, Float] {}   // and not this one

@main def Test =
  println(Use.cell.getClass == Lib.cell.getClass)
  println(Use.other.asInstanceOf[Cell[Int, Float]].first(3, 1f))
