# Executable form of README.md, run by bin/proscala-test.
ZFLAG=-Zspreadable-varargs

with_feature() {
  compiles $ZFLAG -experimental -d . defs.scala
  compiles $ZFLAG -experimental -Werror -cp . -d . use.scala
  runs 'f\(a, \+2\); f\(\); applied; other; a\+2; none' . Test
  # the wrappers which spread are gone from the compiled code
  [ -z "$(find . -name '*anon*.class' -path '*use*')" ] || fail "a wrapper class was emitted"
  # a collection with no instance is no sequence
  fails_with 'Sealed\[String\].* is not a valid result type of an unapplySeq' $ZFLAG -experimental -cp . -d . refused.scala
}

without_feature() {
  # Upstream has no scala.Spreadable (it lives in proscala-library), so supply a
  # stand-in on -cp; that comes after the compiler's own classpath, so Proscala
  # still resolves its real one. Either way the pattern is rejected.
  mkdir -p stub
  printf '%s\n' 'package scala' \
    'trait Spreadable[T]:' '  type Out' '  def spread(value: T): Out' > stub/Spreadable.scala
  compiles -d stub stub/Spreadable.scala
  compiles -experimental -cp stub -d . defs.scala
  fails_with 'Series\[Term\]\).* is not a valid result type of an unapplySeq' -experimental -cp stub:. -d . use.scala
}
