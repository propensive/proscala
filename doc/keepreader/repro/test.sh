# Executable form of README.md, run by bin/proscala-test.

with_feature() {
  fails_with 'Cannot call update method add of ' -experimental -d . frozen.scala
  [[ "$OUTPUT" == *'Cannot call update method set of '* ]] || fail "expected the call of set to be refused too"
}

without_feature() {
  # Fixed upstream by #27528, in 3.10.2-RC1: run this against 3.10.1 or earlier.
  fails_with 'Cannot call update method set of ' -experimental -d . frozen.scala
  [[ "$OUTPUT" != *'Cannot call update method add of '* ]] || fail "the call of add is refused: upstream has the fix here"
}
