# Executable form of README.md, run by bin/proscala-test.
ZFLAG=-Zgatherable-patterns

with_feature() {
  compiles $ZFLAG -experimental -Werror -d . defs.scala use.scala
  runs '1 and 3 more, totalling 9; 1, 2 and 0 more; 0 in all; -1; 0' . Test
  # with no instance in scope the variable is a `Seq`, and that is no error
  compiles $ZFLAG -experimental -d . missing.scala
}

without_feature() {
  # Upstream has no scala.Gatherable (it lives in proscala-library), so supply a
  # stand-in on -cp; that comes after the compiler's own classpath, so Proscala
  # still resolves its real one. Either way `rest` is a `Seq` in the pattern.
  mkdir -p stub
  printf '%s\n' 'package scala' \
    'trait Gatherable[T]:' '  type Out' '  def gather(elements: Seq[T]): Out' > stub/Gatherable.scala
  compiles -d stub stub/Gatherable.scala
  fails_with 'value total is not a member of Seq\[Int\]' -experimental -cp stub -d . defs.scala use.scala
  compiles -experimental -cp stub -d . missing.scala
}
