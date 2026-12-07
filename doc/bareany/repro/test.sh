# Executable form of README.md, run by bin/proscala-test.
ZFLAG=-Zbare-any

with_feature() {
  # the names are free for dynamic fields, extension methods and outer definitions
  compiles $ZFLAG -d . record.scala
  runs 'daily; an hour; ding: supper; told 3' . Test
  # the members are reached through scala.Universal
  compiles $ZFLAG -experimental -d . gate.scala
  runs 'passed' . Gates
  # and not directly
  fails_with 'wait is a universal member of AnyRef, which -Zbare-any hides' $ZFLAG -d . monitor.scala
  fails_with 'equals is a universal member of Any, which -Zbare-any hides' $ZFLAG -d . equality.scala
  fails_with 'getClass is a universal member of Any, which -Zbare-any hides' $ZFLAG -d . equality.scala
  fails_with 'toString is a universal member of Any, which -Zbare-any hides' $ZFLAG -d . text.scala
  fails_with 'asInstanceOf is a universal member of Any, which -Zbare-any hides' $ZFLAG -d . cast.scala
  fails_with 'call scala.Universal.cast instead' $ZFLAG -d . cast.scala
  # and those which could be overridden are final
  fails_with 'toString is a universal member of Any, which -Zbare-any makes final' $ZFLAG -d . final.scala
  fails_with 'clone is a universal member of AnyRef, which -Zbare-any makes final' $ZFLAG -d . final.scala
}

without_feature() {
  # Upstream: every reference is a monitor and every value has equals, and the members win
  compiles -d . monitor.scala
  compiles -d . equality.scala
  compiles -d . final.scala
  compiles -d . text.scala
  compiles -d . cast.scala
  fails_with 'too many arguments for method notify(All)? in class Object' -d . record.scala
}
