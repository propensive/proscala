object Instance:
  val table: Keys[Int] = new Table[Int, Float] {}

@main def Made = println(Instance.table.defines(1))
