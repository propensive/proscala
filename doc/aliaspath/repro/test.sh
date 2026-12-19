# Executable form of README.md, run by bin/proscala-test.

with_feature() {
  compiles -d . brand.scala
}

without_feature() {
  fails_with 'is boxed but' -d . brand.scala
}
