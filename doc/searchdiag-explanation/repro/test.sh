# Executable form of README.md, run by bin/proscala-test.
ZFLAG=-Zexplanation-givens

with_feature() {
  compiles -d . Macro_1.scala
  fails_with 'CUSTOM EXPLANATION: Missing' $ZFLAG -cp . -d . Test_2.scala
  fails_with 'CUSTOM EXPLANATION: Holder' $ZFLAG -cp . -d . Nested_2.scala
  fails_with 'CUSTOM EXPLANATION: scala\.util\.NotGiven\[Present\]' $ZFLAG -cp . -d . NotGiven_2.scala
  compiles $ZFLAG -cp . -d . Pos_2.scala
  compiles $ZFLAG -cp . -d . Inline_2.scala
  compiles $ZFLAG -cp . -d . Candidate_2.scala
}

without_feature() {
  # Without the flag an `@internal.explanation` given is an ordinary given: `first` and
  # `second` are candidates in every search, and are ambiguous.
  compiles -d . Macro_1.scala
  fails_with 'Ambiguous given instances' -cp . -d . Candidate_2.scala
}
