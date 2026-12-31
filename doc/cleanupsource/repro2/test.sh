# Executable form of README.md, run by bin/proscala-test.

library() { ls "$DIST"/lib/scala-library*.jar | head -1; }

with_feature() {
  # before upstream #27612 `SpecializeInlineTraits` left no reference to the empty package
  upstream_has 439b249b1e2629e22c0bab7c4a2c13d1850c3714 || skip "upstream has no #27612"
  mkdir lib
  compiles -experimental -language:experimental.inlineTraits -d lib Snapshot.scala
  compiles -d . Repro.scala
  runs '^whole$' . Repro "lib:$(library)" Parser.scala
  [ "$(printf '%s\n' "$OUTPUT" | grep -c "the empty package's info is as it was")" = 3 ] || fail "a run left the empty package's symbol spoiled"
}
