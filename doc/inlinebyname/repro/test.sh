# Executable form of README.md, run by bin/proscala-test.

with_feature() {
  mkdir -p out
  compiles -d out Lib.scala
  compiles -classpath out -d out Use.scala
}

without_feature() {
  mkdir -p out
  compiles -d out Lib.scala
  fails_with 'cannot flow into capture set' -classpath out -d out Use.scala
}
