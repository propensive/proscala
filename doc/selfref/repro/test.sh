# Executable form of README.md, run by bin/proscala-test.

with_feature() {
  compiles -d . self.scala
}

without_feature() {
  fails_with 'Required: D.this.Self' -d . self.scala
}
