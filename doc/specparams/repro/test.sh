# Executable form of README.md, run by bin/proscala-test.

with_feature() {
  mkdir lib
  compiles -experimental -d lib lib.scala
  compiles -experimental -cp lib -d . test.scala
  runs '^true$' lib:. Test
  compiles -experimental -cp lib -d . instance.scala
  runs '^true$' lib:. Made
}

without_feature() {
  mkdir lib
  compiles -experimental -d lib lib.scala
  fails_with 'Name clash between inherited members' -experimental -cp lib -d . test.scala
  fails_with 'unknown base type Keys\[K\] & Keys\[Int\]' -experimental -cp lib -d . instance.scala
}
