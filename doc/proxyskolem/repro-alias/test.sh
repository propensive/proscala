# Executable form of README.md, run by bin/proscala-test.
# Upstream compiles this file: the reproduction guards what the patch must not break.

with_feature() {
  upstream_has 29497c036206d8cf4882b9b8374b2375c031adbc || skip "upstream 3.9 rejects the file itself (3.9.0 gives the same mismatch), with the patch or without"
  compiles -d . alias.scala
}
