# Executable form of README.md, run by bin/proscala-test.

with_feature() {
  compiles -d . format.scala
}

without_feature() {
  fails_with 'Required: Object\^' -d . format.scala
}
