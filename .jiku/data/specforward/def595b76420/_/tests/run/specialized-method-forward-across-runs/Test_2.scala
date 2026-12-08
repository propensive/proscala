//> using options -experimental

@main def Test =
  val direct = Lib.make[Char, Float]('a', 0.5f)
  println(direct.key)
  val forwarded = Lib.forward[Char]('b')
  println(forwarded.key)
  println(forwarded.value)
  println(forwarded.getClass == direct.getClass)
  println(Lib.twice[Long](3L).key)
  println(Lib.maker[Int].make(4).asInstanceOf[Cell[Int, Float]].value)
  val holder = new Holder[Double] {}
  println(holder.hold(5, 4.5).value)
  println(holder.held(5).key)
  println(Lib.masked(7).key)
  println(Lib.remasked(7).key)
  println(Lib.masked(7).getClass == Lib.remasked(7).getClass)
