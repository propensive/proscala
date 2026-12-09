# Executable form of README.md, run by bin/proscala-test.

with_feature() {
  compiles -d . lib.scala
  compiles -cp "$COMPILER_CP" -d . Warm.scala
  runs '^a warm compiler agrees$' . Warm -usejavacp
}

without_feature() {
  compiles -d . lib.scala
  compiles -cp "$COMPILER_CP" -d . Warm.scala
  runs '^a warm compiler differs after safely, parse$' . Warm -usejavacp
}
