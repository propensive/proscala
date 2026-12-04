# Executable form of README.md, run by bin/proscala-test.

with_feature() {
  compiles -experimental -d . macro.scala
  compiles -experimental -cp . -d . use.scala
  runs '9 scala.Int' . Test
}

without_feature() {
  fails_with 'Quote pattern can only match scrutinees of type scala\.quoted\.Expr' -experimental -d . macro.scala
}
