# Executable form of README.md, run by bin/proscala-test.

with_feature() {
  compiles -d . lib.scala
  compiles -cp . -d . use.scala
}

without_feature() {
  upstream_has ee3246d66707bd1338983569cacd7425515c74e0 || skip "an upstream before #27643 accepts the call"
  compiles -d . lib.scala
  fails_with 'Required: \(\) \?-> Unit' -cp . -d . use.scala
}
