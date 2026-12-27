# Executable form of README.md, run by bin/proscala-test.
ZFLAG=-Zhuge-methods

with_feature() {
  reports 'The bytecode of method huge of Sums is [0-9]+ bytes long' $ZFLAG -d . Sums.scala
  reports 'HotSpot does not compile a method of more than 8000 bytes' $ZFLAG -d . Sums.scala
  # `huge` alone: `small` and `split` are under the limit, `quiet` is marked @nowarn, and the
  # static initializer of `Table` runs once
  reports '^1 warning found' $ZFLAG -d . Sums.scala
  # a warning like any other: an error under -Werror, and silenced by its text
  fails_with 'under -Werror' $ZFLAG -Werror -d . Sums.scala
  compiles $ZFLAG -Werror '-Wconf:msg=HotSpot does not compile:s' -d . Sums.scala
  # the program is what it was: the class is the same, byte for byte, as without the flag
  mkdir plain
  compiles -d plain Sums.scala
  cmp -s Sums.class plain/Sums.class || fail "the flag changed the class file"
}

without_feature() {
  # upstream writes the method without a word
  compiles -Werror -d . Sums.scala
}
