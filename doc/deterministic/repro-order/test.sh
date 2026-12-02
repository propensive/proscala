# Executable form of README.md, run by bin/proscala-test.
ZFLAG=-Zdeterministic

# both <option>...: the four sources, compiled in one order into `forwards`
# and in the opposite order into `backwards`
both() {
  mkdir -p forwards backwards
  compiles "$@" -d forwards Macro.scala Early.scala Late.scala Use.scala
  compiles "$@" -d backwards Use.scala Late.scala Early.scala Macro.scala
}

names() { java -cp "$1:$JAVA_CP" demo.show; }

with_feature() {
  both $ZFLAG
  diff -r forwards backwards >/dev/null \
    || fail "the output depends on the order of the sources: $(names forwards) / $(names backwards)"
}

without_feature() {
  both
  ! diff -r forwards backwards >/dev/null \
    || fail "the order of the sources made no difference: $(names forwards)"
}
