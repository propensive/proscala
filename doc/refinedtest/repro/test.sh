# Executable form of README.md, run by bin/proscala-test.
ZFLAG=-Zrefined-type-tests

with_feature() {
  compiles $ZFLAG -d . repro.scala
  runs 'circle other' . Test
}

without_feature() {
  reports 'cannot be checked at runtime' -d . repro.scala
  runs 'circle circle' . Test
}
