# Executable form of README.md, run by bin/proscala-test.

with_feature() {
  compiles -d . widening.scala
}

without_feature() {
  upstream_has ee3246d66707bd1338983569cacd7425515c74e0 || skip "an upstream before #27643 accepts the program"
  fails_with 'Required: Mul\{type Self = internal.F64\^' -d . widening.scala
}
