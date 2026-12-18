# Executable form of README.md, run by bin/proscala-test.

with_feature() {
  compiles -d . compound.scala
}

without_feature() {
  fails_with 'value \+= is not a member of Int' -d . compound.scala
}
