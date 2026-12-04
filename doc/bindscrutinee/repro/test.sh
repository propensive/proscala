# Executable form of README.md, run by bin/proscala-test.
ZFLAG=-Zscrutinee-binders

with_feature() {
  compiles $ZFLAG -d . repro.scala
}

without_feature() {
  fails_with 'Found: +\(open : Boxes\.Open\)' -d . repro.scala
}
