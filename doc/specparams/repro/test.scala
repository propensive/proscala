object Use:
  val defined = Lib.defines[Int, Float](Lib.table, 1)

@main def Test = println(Use.defined)
