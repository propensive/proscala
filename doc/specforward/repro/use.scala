object Use:
  val direct = Lib.make[Char, Float]
  val forwarded = Lib.forward[Char]

@main def Test = println(Use.forwarded.getClass == Use.direct.getClass)
