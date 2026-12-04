# Executable form of README.md, run by bin/proscala-test.

with_feature() {
  compiles -d . macro.scala
  compiles -cp . -d . use.scala
  runs '42' . Test
}

without_feature() {
  fails_with 'Malformed macro' -d . macro.scala
}
