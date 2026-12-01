# Executable form of README.md, run by bin/proscala-test.

with_feature() {
  mkdir -p out
  compiles -d out Macro.scala
  # the macro's message, twice: as an expression and as a pattern
  fails_with 'Use\.scala:5:9' -classpath out -d out Use.scala
  printf '%s\n' "$OUTPUT" | grep -q '^2 errors found' || fail "expected two errors, one for each use"
  [ "$(printf '%s\n' "$OUTPUT" | grep -c 'the pattern (abc is not valid: a group was not closed')" = 2 ] \
    || fail "expected the macro's message for each use"
  # and nothing about a member, or an extension method
  ! printf '%s\n' "$OUTPUT" | grep -Eq 'is not a member of|An extension method was tried' \
    || fail "the macro's error is still wrapped in a 'not a member' error"
}

without_feature() {
  mkdir -p out
  compiles -d out Macro.scala
  fails_with 'value q is not a member of StringContext' -classpath out -d out Use.scala
  reports 'An extension method was tried, but could not be fully constructed' -classpath out -d out Use.scala
}
