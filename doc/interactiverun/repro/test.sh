# Executable form of README.md, run by bin/proscala-test.

library() { echo "$(ls "$DIST"/lib/scala-library*.jar | head -1):$(ls "$DIST"/lib/scala3-library*.jar | grep -v sjs | head -1)"; }

with_feature() {
  # a driver which extends InteractiveDriver, outside the compiler; upstream #26776
  # changed the arguments InteractiveDriver is constructed with
  if upstream_has 96cca47789f07eff564b62bbe21a4787c9c87949
  then compiles -d . Base.scala Session.scala
  else compiles -d . BaseBefore.scala Session.scala
  fi
  # 4000 definitions take a few seconds to type: long enough to be cancelled in
  runs '^done$' . Repro 4000 "$(library)"
  for line in \
    "the subclass's compiler made the run" \
    'the cancelled run says it was cancelled' \
    "the file's trees are those of the run before" \
    'the same file then finished without errors' \
    'runs cancelled at any moment were cancelled or had finished' \
    'a run which met a fatal error says so' \
    'a run cancelled during an import suggestion says it was cancelled'
  do printf '%s\n' "$OUTPUT" | grep -qx "ok: $line" || fail "not shown: $line"
  done
}
