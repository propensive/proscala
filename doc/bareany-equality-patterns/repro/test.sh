# Executable form of README.md, run by bin/proscala-test.
ZFLAG=-Zbare-patterns

with_feature() {
  mkdir -p a b
  # a stable identifier is matched by the extension method which checked it,
  # also where the match was inlined from another file
  compiles -Zbare-equality $ZFLAG -d a patterns.scala
  compiles -Zbare-equality $ZFLAG -cp a -d a use.scala
  runs 'true found true false' a Patterns
  # and a match on literals is still a switch
  compiles -Zbare-equality $ZFLAG -Werror -d b switch.scala
}

without_feature() {
  mkdir -p a
  # -Zbare-equality alone checks the pattern, and matches it by `equals`
  compiles -Zbare-equality -d a patterns.scala
  compiles -Zbare-equality -cp a -d a use.scala
  runs 'false missing false false' a Patterns
}
