# Executable form of README.md, run by bin/proscala-test.

with_feature() {
  compiles -d . macros.scala
  compiles -Wunused:imports -Werror -cp . -d . use.scala
}

without_feature() {
  compiles -d . macros.scala
  fails_with 'unused import' -Wunused:imports -Werror -cp . -d . use.scala
}
