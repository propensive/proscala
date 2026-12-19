# Executable form of README.md, run by bin/proscala-test.

with_feature() {
  compiles -d . uses.scala
}

without_feature() {
  fails_with 'Illegal access to .* which is hidden by the previous definition' -d . uses.scala
}
