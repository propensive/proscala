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
  # what the driver holds does not grow, and nothing of the third run is left
  runs '^level$' . Repro src "$(library)"
  printf '%s\n' "$OUTPUT" | grep -qx "of the third run, collected: the class's symbol true, a method's symbol true" || fail "a symbol of the third run is still held"
}

without_feature() {
  build
  # every version is held
  runs '^grows$' . Repro src "$(library)"
  printf '%s\n' "$OUTPUT" | grep -qx "of the third run, collected: the class's symbol false, a method's symbol false" || fail "the symbols of the third run were collected"
}
