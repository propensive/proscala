# Executable form of README.md, run by bin/proscala-test.

with_feature() {
  compiles -d . quote.scala
}

without_feature() {
  fails_with 'Required: scala.quoted.Expr\[Cap\^' -d . quote.scala
}
