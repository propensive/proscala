# Executable form of README.md, run by bin/proscala-test.

with_feature() {
  compiles -d . sink.scala
  runs 'started' . run
  # the parameters are still compared, now with those of the refined type
  fails_with 'Required: \(f: \(\) ->\{C\} Unit\)' -d . leak.scala
}

without_feature() {
  upstream_has ee3246d66707bd1338983569cacd7425515c74e0 || skip "an upstream before #27643 has no checkSAMClosure, and accepts the lambda"
  fails_with 'Sink\.this\.Self' -d . sink.scala
  fails_with 'Leak\.this\.Self' -d . leak.scala
}
