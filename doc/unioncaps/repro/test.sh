# Executable form of README.md, run by bin/proscala-test.
ZFLAG=-Zunion-captures

with_feature() {
  compiles $ZFLAG -d . repro.scala
  compiles $ZFLAG -d . aliased.scala
}

without_feature() {
  fails_with 'capability `any\.rd` is not classified as trait Unscoped' -d . repro.scala
  # The aliased union lost its `^{}` because cc.Setup mapped a type twice; upstream
  # #27730 (on main, in the 3.11 cycle) maps it once, and the file compiles there.
  if upstream_has ec90b73676854266ff0168939d8d9119cc378065; then
    compiles -d . aliased.scala
  else
    fails_with 'capability `any\.rd` is not classified as trait Unscoped' -d . aliased.scala
  fi
}
