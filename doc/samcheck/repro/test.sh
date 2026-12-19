# Executable form of README.md, run by bin/proscala-test.

ZFLAG=-Zcheck-sam-closures

with_feature() {
  if upstream_has ee3246d66707bd1338983569cacd7425515c74e0; then
    # Upstream #27643 checks a SAM closure in place, on every platform, with or
    # without the flag: the same three sources are rejected, as mismatches between
    # the lambda's type and the type of the method it implements (and `Hidden.scala`,
    # whose result is checked as the body's expected type by `samresult`, as a
    # method's is: its fresh result hides a parameter).
    fails_with 'capability `cell` cannot flow into capture set \{\}' $ZFLAG -d . Result.scala
    fails_with 'hides parameter cell' $ZFLAG -d . Hidden.scala
    fails_with 'Required: \(value: Cell\^' $ZFLAG -d . Root.scala
    fails_with 'capability `cell` cannot flow into capture set \{\}' -d . Result.scala
    fails_with 'hides parameter cell' -d . Hidden.scala
  else
    fails_with 'capability `cell` cannot flow into capture set' $ZFLAG -d . Result.scala
    fails_with "method wrap's result type Box\^ hides parameter cell" $ZFLAG -d . Hidden.scala
    fails_with 'Type variable self of trait Maker cannot be instantiated to Cell\^' $ZFLAG -d . Root.scala
  fi
}

without_feature() {
  compiles -d . Result.scala
  compiles -d . Hidden.scala
  compiles -d . Root.scala
}
