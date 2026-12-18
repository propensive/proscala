# Executable form of README.md, run by bin/proscala-test.

with_feature() {
  compiles -d . closure.scala
}

without_feature() {
  fails_with 'does not conform to lower bound|cannot flow into capture set' -d . closure.scala
}
