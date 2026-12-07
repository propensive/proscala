# Executable form of README.md, run by bin/proscala-test.
# Always on: no -Z flag. Neither a.scala nor use.scala enables separation
# checking; lib.scala does, and is compiled first.
CC="-experimental -Ycc-new"

with_feature() {
  compiles $CC -d . a.scala
  compiles $CC -d . lib.scala
  compiles $CC -cp . -d . use.scala
}

without_feature() {
  fails_with 'Array\[Byte\] is a pure type, it makes no sense to add a capture set to it' $CC -d . a.scala
  compiles $CC -d . lib.scala
  fails_with 'Arr\[Byte\] is a pure type, it makes no sense to add a capture set to it' $CC -cp . -d . use.scala
}
