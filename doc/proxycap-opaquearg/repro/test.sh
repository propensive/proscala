# Executable form of README.md, run by bin/proscala-test.

with_feature() {
  compiles -d . lib.scala
  fails_with 'Local any created in method \$anonfun of parameter parameter table .* leaks into capture scope' -cp . -d . direct.scala
  fails_with 'Local any created in method \$anonfun of parameter parameter table .* leaks into capture scope' -cp . -d . escape.scala
  fails_with 'Separation failure: the value assigned to val later refers to parameter table' -cp . -d . escape.scala
  compiles -cp . -d . fine.scala
}

without_feature() {
  # Upstream refuses the call of `build`, and accepts the same call through `viaInline`
  compiles -d . lib.scala
  fails_with 'leaks into capture scope' -cp . -d . direct.scala
  compiles -cp . -d . escape.scala
}
