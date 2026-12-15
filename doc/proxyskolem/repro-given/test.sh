# Executable form of README.md, run by bin/proscala-test.

F="-experimental -Ycc-new -language:experimental.separationChecking"

with_feature() {
  compiles $F -d . given.scala
}

without_feature() {
  fails_with 'Illegal capture reference: \(\?1 : Any\)|IllegalCaptureRef' $F -d . given.scala
}
