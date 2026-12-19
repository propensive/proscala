# Executable form of README.md, run by bin/proscala-test.

with_feature() {
  compiles -d . spread.scala
  runs 'joined 0' . run
}

without_feature() {
  upstream_has ee3246d66707bd1338983569cacd7425515c74e0 || skip "before upstream #27643 capture checking ran after ElimRepeated, and never saw the type tree"
  fails_with 'Found: +\(Buf\^\{any\.rd\}\)\*' -d . spread.scala
}
