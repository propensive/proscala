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
  # a class of each source is found
  runs '^errors: 0$' . Repro src Use.scala "$(library)"
  # and the source which cannot be outlined is named
  printf '%s\n' "$OUTPUT" | grep -q '^Sources which could not be outlined' || fail "no warning of the sources left out"
  printf '%s\n' "$OUTPUT" | grep -q '^  src/lib/Legacy\.java: ' || fail "the source left out is not named"
}

without_feature() {
  build
  # the three sources are left out, and nothing says so
  runs '^errors: 4$' . Repro src Use.scala "$(library)"
  for class in Empty Several Both
  do printf '%s\n' "$OUTPUT" | grep -qx "type $class is not a member of lib" || fail "$class was found"
  done
  printf '%s\n' "$OUTPUT" | grep -q 'could not be outlined' && fail "a source left out was named"
  true
}
