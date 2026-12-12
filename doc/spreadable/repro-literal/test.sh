# Executable form of README.md, run by bin/proscala-test.
# A regression test for an earlier version of the patch, which left a cast
# around the literal. Stock Scala has no Spreadable, and without the flag the
# splice is rejected, so there is no upstream behaviour to compare.
ZFLAG=-Zspreadable-varargs

with_feature() {
  compiles $ZFLAG -experimental -d . rep.scala
  compiles $ZFLAG -experimental -cp . -d . macro.scala
  compiles $ZFLAG -experimental -cp . -d . use.scala
}
