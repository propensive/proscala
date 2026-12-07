# Executable form of README.md, run by bin/proscala-test.

F="-experimental -language:experimental.inlineTraits -language:experimental.captureChecking -language:experimental.separationChecking"

with_feature() {
  mkdir -p lib a b c
  compiles $F -d lib library.scala
  compiles $F -cp lib -d a tests.scala
  compiles $F -cp lib -d b second.scala tests.scala
  compiles $F -cp lib -d c tests.scala second.scala
}

without_feature() {
  mkdir -p lib a b c
  compiles $F -d lib library.scala
  compiles $F -cp lib -d a tests.scala
  # whichever file comes second is the one refused
  fails_with 'tests\.scala:14:31' $F -cp lib -d b second.scala tests.scala
  [[ "$OUTPUT" == *'is not included in the allowed capture set'* ]] || fail "expected a capture checking error"
  fails_with 'second\.scala:10:29' $F -cp lib -d c tests.scala second.scala
}
