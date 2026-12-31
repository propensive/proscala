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
  runs '^whole$' . Repro "$(library)"
}

without_feature() {
  build
  runs '^spoiled$' . Repro "$(library)"
  printf '%s\n' "$OUTPUT" | grep -q 'the info of scala.Unit is an error' || fail "scala.Unit was not given an error"
}
