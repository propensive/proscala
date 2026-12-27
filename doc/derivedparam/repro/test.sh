# Executable form of README.md, run by bin/proscala-test.
#
# Each pair of sources is compiled in both orders, into a directory of its own.

with_feature() {
  mkdir a b c d
  # the result of `View(ref)` reads the argument, whichever source is checked first
  compiles -d a defs.scala use.scala
  compiles -d b use.scala defs.scala
  # so the form reads `ref`, and may not be given it to write to
  fails_with 'Separation failure' -d c defs.scala fill.scala
  fails_with 'Separation failure' -d d fill.scala defs.scala
}

without_feature() {
  mkdir a b c d
  # with `defs.scala` checked first the result is left naming the method's own parameter:
  # a mismatch which is not one,
  fails_with 'Required: View\^\{ref².rd\}' -d a defs.scala use.scala
  compiles -d b use.scala defs.scala
  # and a separation failure which is not reported
  compiles -d c defs.scala fill.scala
  fails_with 'Separation failure' -d d fill.scala defs.scala
}
