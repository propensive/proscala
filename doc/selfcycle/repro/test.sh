# Executable form of README.md, run by bin/proscala-test.

with_feature() {
  compiles -d . Lib.scala
  compiles -cp . -d . Use.scala
}

without_feature() {
  compiles -d . Lib.scala
  fails_with 'Cyclic reference involving class Run' -cp . -d . Use.scala
}
