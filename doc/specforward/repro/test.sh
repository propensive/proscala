# Executable form of README.md, run by bin/proscala-test.

with_feature() {
  mkdir lib
  compiles -experimental -d lib lib.scala
  compiles -experimental -cp lib -d . use.scala
  runs '^true$' lib:. Test
}

without_feature() {
  mkdir lib
  compiles -experimental -d lib lib.scala
  fails_with 'Found: +\(evidence\$1 : Specialized\[K\]\)' -experimental -cp lib -d . use.scala
}
