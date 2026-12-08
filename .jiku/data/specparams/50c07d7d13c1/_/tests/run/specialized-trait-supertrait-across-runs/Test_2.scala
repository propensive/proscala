//> using options -experimental

@main def Test =
  // a type test in inlined code
  println(Lib.defines[Int, Float](Lib.pairs, 1))
  println(Lib.defines[Long, Float](Lib.pairs, 1L))
  // new instances, of a specialization the library has and of one it has not
  val pairs: Pairs[Int, Float] = new Pairs[Int, Float] {}
  println(pairs.defines(2))
  val longs: Keys[Long] = new Pairs[Long, Double] {}
  println(longs.defines(2L))
  val table = new Table[Int, String]("a") {}
  println(table.value)
  val keys: Keys[Int] = table
  println(keys.defines(3))
  println(table.getClass.getInterfaces.map(_.getName).toList)
