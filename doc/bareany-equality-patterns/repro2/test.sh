# Executable form of README.md, run by bin/proscala-test.
ZFLAG=-Zbare-patterns

with_feature() {
  # the capture checker rechecks the pattern which compares a stable identifier;
  # it runs before the pattern matcher only from upstream #27643 on, and
  # elsewhere this is one more file which compiles
  compiles $ZFLAG -d . colours.scala
}
