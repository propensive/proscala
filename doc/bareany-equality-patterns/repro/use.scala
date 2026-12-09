// Compiled after `patterns.scala`, with no `==` of its own in scope.
@main def Patterns(): Unit =
  val two = Name("two")
  println(s"${is(Name("Two"), two)} ${within(Some(Name("TWO")), two, Name("one"))} ${inlined(Name("tWo"), two)} ${is(Name("three"), two)}")
