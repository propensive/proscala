# Executable form of README.md, run by bin/proscala-test.

library() { echo "$(ls "$DIST"/lib/scala-library*.jar | head -1):$(ls "$DIST"/lib/scala3-library*.jar | grep -v sjs | head -1)"; }

# upstream #26776 changed the arguments InteractiveDriver is constructed with
build() {
  if upstream_has 96cca47789f07eff564b62bbe21a4787c9c87949
  then compiles -d . Base.scala Repro.scala
  else compiles -d . BaseBefore.scala Repro.scala
  fi
}

with_feature() {
  build
  runs '^level$' . dotty.tools.dotc.Repro "$(library)"
  printf '%s\n' "$OUTPUT" | grep -qx 'sources kept after 2 runs: 1; after 50 runs: 1' || fail "the map is not that of one run"
}

without_feature() {
  build
  runs '^grows$' . dotty.tools.dotc.Repro "$(library)"
  printf '%s\n' "$OUTPUT" | grep -qx 'sources kept after 2 runs: 2; after 50 runs: 50' || fail "the map does not hold every version"
}
