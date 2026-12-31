# Executable form of README.md, run by bin/proscala-test.

library() { ls "$DIST"/lib/scala-library*.jar | head -1; }

with_feature() {
  mkdir lib
  compiles -experimental -language:experimental.inlineTraits -d lib Snapshot.scala
  compiles -d . Repro.scala
  runs '^whole$' . Repro "lib:$(library)" Parser.scala
  [ "$(printf '%s\n' "$OUTPUT" | grep -c "the empty package's info is as it was")" = 3 ] || fail "a run left the empty package's symbol spoiled"
}
