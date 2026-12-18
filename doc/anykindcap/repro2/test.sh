# Executable form of README.md, run by bin/proscala-test.

with_feature() {
  compiles -d . inferred.scala
}

without_feature() {
  fails_with 'Required: Inv\[Cap\^' -d . inferred.scala
}
