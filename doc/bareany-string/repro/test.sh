# Executable form of README.md, run by bin/proscala-test.
ZFLAG=-Zbare-string

with_feature() {
  mkdir -p a b c d
  # the names of String's members are free for extension methods
  compiles $ZFLAG -Werror -d d shadow.scala
  runs '-1 None' d Shadow
  # which reach the members they replace through scala.Primitive
  compiles $ZFLAG -experimental -Werror -d a text.scala
  runs '2 Some\(a\) None' a Test
  # the members are not found directly
  fails_with 'substring is a member of String, which -Zbare-string hides' $ZFLAG -d b direct.scala
  fails_with 'call scala.Primitive.substring instead' $ZFLAG -d b direct.scala
  # nor through Predef's views of a String as a collection
  fails_with 'value head is not a member of String' $ZFLAG -d b views.scala
  fails_with 'parameter text does not take parameters' $ZFLAG -d b views.scala
  fails_with 'Required: Seq\[Char\]' $ZFLAG -d b views.scala
  # nor are StringContext's interpolators, whose names are free in the same way
  fails_with 's is an interpolator of StringContext, which -Zbare-string hides' $ZFLAG -d b anything.scala
  fails_with 'call scala.Primitive.s instead' $ZFLAG -d b anything.scala
  mkdir -p e
  compiles $ZFLAG -experimental -Werror -d e interpolate.scala
  runs 'hello world' e Interpolate
  # constructors, +, static methods, equality and the members of CharSequence stay
  compiles $ZFLAG -d c kept.scala
  runs 'abc 3 true' c Kept
}

without_feature() {
  mkdir -p b c d
  # Upstream: the members win, and the extension methods are never called
  reports 'Extension method length will never be selected' -d d shadow.scala
  runs '3 a' d Shadow
  compiles -d b direct.scala
  compiles -d b views.scala
  compiles -d b anything.scala
  compiles -d c kept.scala
  runs 'abc 3 true' c Kept
}
