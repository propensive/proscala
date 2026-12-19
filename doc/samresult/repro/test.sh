# Executable form of README.md, run by bin/proscala-test.

with_feature() {
  compiles -d . sam.scala
  # what is not fresh is still rejected, as the method of a class is
  fails_with 'result type Box\^ hides parameter cell' -d . hidden.scala
}

without_feature() {
  upstream_has ee3246d66707bd1338983569cacd7425515c74e0 || skip "an upstream before #27643 has no checkSAMClosure, and accepts the lambda"
  fails_with 'Required: \(value: String\) ->\{monitor\} Stream' -d . sam.scala
  fails_with 'cannot subsume `cell`' -d . hidden.scala
}
