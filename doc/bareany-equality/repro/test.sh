# Executable form of README.md, run by bin/proscala-test.
ZFLAG=-Zbare-equality

with_feature() {
  mkdir -p a b c d e
  # == and != are the extension methods, also for a pattern which is a stable identifier
  compiles $ZFLAG -experimental -d a typeclass.scala
  runs 'true true true true' a Test
  # and are errors where the extension method's evidence is missing
  fails_with 'No given instance of type Comparable\[Array\[Int\], Array\[Int\]\]' $ZFLAG -experimental -d b mutable.scala
  fails_with 'No given instance of type Comparable\[Int, Long\]' $ZFLAG -experimental -d b mutable.scala
  # or where there is no extension method
  fails_with '== is hidden by -Zbare-equality, and no extension method == applies' $ZFLAG -d c bare.scala
  fails_with '!= is hidden by -Zbare-equality, and no extension method != applies' $ZFLAG -d c bare.scala
  # an inline == which is Universal.equal is the comparison itself
  compiles $ZFLAG -experimental -Yexplicit-nulls -d d nulls.scala
  runs '0 4 zero other' d Nulls
  # a pattern which is a literal, a constant, an object or an enum case needs no evidence
  compiles $ZFLAG -experimental -d e patterns.scala
  runs 'one three two null none lone red other' e Patterns
}

without_feature() {
  mkdir -p a b c
  # Upstream: the members win, whatever is in scope
  compiles -d c bare.scala
  compiles -experimental -d b mutable.scala
  compiles -experimental -d a typeclass.scala
  runs 'true true false true' a Test
}
