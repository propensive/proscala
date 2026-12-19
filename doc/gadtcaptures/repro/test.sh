# Executable form of README.md, run by bin/proscala-test.

with_feature() {
  compiles -d . detect.scala
}

without_feature() {
  fails_with 'Required: +Buf\^\{\}' -d . detect.scala
}
