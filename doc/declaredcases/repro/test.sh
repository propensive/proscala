# Executable form of README.md, run by bin/proscala-test.
ZFLAG=-Zdeclared-cases

with_feature() {
  compiles $ZFLAG -d . list.scala
  # the two cases are all there is: no warning, so nothing for -Werror to object to
  compiles $ZFLAG -Werror -cp . -d . total.scala
  runs '^0 2$' . total
  # and a match which leaves a list out is reported, with the list it leaves out
  fails_with 'It would fail on pattern case: lib\.::\(_, Nil\)' $ZFLAG -Werror -cp . -d . partial.scala
}

without_feature() {
  compiles -d . list.scala
  # a match on a type which is no class is not checked: the match which leaves a list out passes
  compiles -Werror -cp . -d . partial.scala
  # and where it is checked, the match which leaves nothing out is reported
  fails_with 'It would fail on pattern case: _: lib\.List\[Int\]' -Ycheck-all-patmat -Werror -cp . -d . total.scala
}
