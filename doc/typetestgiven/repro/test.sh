# Executable form of README.md, run by bin/proscala-test.

with_feature() {
  # both matches are exhaustive: no warning, so nothing for -Werror to object to
  compiles -Werror -d . exhaustive.scala
  runs '^2 1 2 1$' . exhaustive
  compiles -d . matchtype.scala
}

without_feature() {
  # the match on `Text`, whose type test is a given with a body, is said not to be exhaustive;
  # that on `Word`, whose type test is an alias given, is not mentioned
  fails_with 'It would fail on pattern case: _: Lib\.Text' -Werror -d . exhaustive.scala
  reports '1 warning found' -d . exhaustive.scala
  # and a match typed against a match type crashes the compiler
  fails_with 'scala\.MatchError: UnApply\(' -d . matchtype.scala
}
