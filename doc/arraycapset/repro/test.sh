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
  if upstream_has ee3246d66707bd1338983569cacd7425515c74e0; then
    # upstream #27643 checks captures before the inliner: the call is checked against
    # the method's signature, and the expansion which had the capture set is not checked
    compiles $CC -cp . -d . use.scala
  else
    fails_with 'Arr\[Byte\] is a pure type, it makes no sense to add a capture set to it' $CC -cp . -d . use.scala
  fi
}
