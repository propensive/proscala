# Executable form of README.md, run by bin/proscala-test.
ZFLAG=-Zbare-primitives

with_feature() {
  mkdir -p a b c d e
  # the names of the primitive classes' members are free for extension methods
  compiles $ZFLAG -Werror -d d shadow.scala
  runs '-1 None' d Shadow
  # which reach the operations they replace through scala.Primitive
  compiles $ZFLAG -experimental -Werror -d a safe.scala
  runs 'None Some\(3\) None Some\(3\) 6' a Test
  # the members are not found directly
  fails_with '\+ is a member of Int, which -Zbare-primitives hides' $ZFLAG -d b direct.scala
  fails_with 'call scala.Primitive.toLong instead' $ZFLAG -d b direct.scala
  # nor through Predef's views of a value, nor its companion's extension methods
  fails_with 'value abs is not a member of Int' $ZFLAG -d b views.scala
  fails_with 'value until is not a member of Int' $ZFLAG -d b views.scala
  fails_with 'value compareTo is not a member of Int' $ZFLAG -d b views.scala
  # equality, &&, || and !, a literal's sign, widening and boxing stay
  compiles $ZFLAG -d c kept.scala
  runs '-3 -3 true' c Kept
  # scala.Primitive has only the operations which the classes have
  fails_with 'scala.Primitive.\+ is not an operation of a primitive class on Int and Boolean' $ZFLAG -experimental -d e misuse.scala
}

without_feature() {
  mkdir -p b c d
  # Upstream: the members win, and the extension methods are never called
  reports 'Extension method \+ will never be selected' -d d shadow.scala
  runs '7 3' d Shadow
  compiles -d b direct.scala
  compiles -d b views.scala
  compiles -d c kept.scala
  runs '-3 -3 true' c Kept
}
