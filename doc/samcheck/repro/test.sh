# Executable form of README.md, run by bin/proscala-test.

ZFLAG=-Zcheck-sam-closures

with_feature() {
  fails_with 'capability `cell` cannot flow into capture set' $ZFLAG -d . Result.scala
  fails_with "method wrap's result type Box\^ hides parameter cell" $ZFLAG -d . Hidden.scala
  fails_with 'Type variable self of trait Maker cannot be instantiated to Cell\^' $ZFLAG -d . Root.scala
}

without_feature() {
  compiles -d . Result.scala
  compiles -d . Hidden.scala
  compiles -d . Root.scala
}
