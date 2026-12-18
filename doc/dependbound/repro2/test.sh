# Executable form of README.md, run by bin/proscala-test.

with_feature() {
  compiles -d . lower.scala
}

without_feature() {
  fails_with 'does not conform to lower bound' -d . lower.scala
}
