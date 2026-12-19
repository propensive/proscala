# Executable form of README.md, run by bin/proscala-test.

with_feature() {
  compiles -Werror -Yexplicit-nulls -d . receive.scala
  runs 'received -1' . run
}

without_feature() {
  # The warning is all a compilation shows of it: the case is then removed, and the
  # program fails with a ClassCastException.
  fails_with 'Unreachable case' -Werror -Yexplicit-nulls -d . receive.scala
}
