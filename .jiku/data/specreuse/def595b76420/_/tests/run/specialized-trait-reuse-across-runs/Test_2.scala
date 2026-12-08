//> using options -experimental

class Named extends Cell[Char, Float]('n', 2.5f):
  override def value: Float = 3.5f

@main def Test =
  // both classes are on the classpath
  val chars = new Cell[Char, Float]('b', 4.5f) {}
  println(chars.getClass == Lib.cell.getClass)
  println(chars.key)
  // the interface is on the classpath, and the implementation class is new
  val longs = new Cell[Long, Float](5L, 5.5f) {}
  println(Lib.longs(longs))
  println(longs.value)
  // neither is
  println(new Cell[Int, Double](6, 6.5) {}.value)
  val named: Cell[Char, Float] = new Named
  println(named.value)
  val refined = new Cell[Char, Float]('r', 7.5f) { override def key: Char = 's' }
  println(refined.key)
  println(new Nest.Box[Int](8) {}.unbox + Nest.box.unbox)
  println(new Nest.Box[Char]('x') {}.unbox)
