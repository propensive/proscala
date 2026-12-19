# Executable form of README.md, run by bin/proscala-test.
# Upstream compiles this file: the reproduction guards what the patch must not break.

with_feature() {
  compiles -d . alias.scala
}
