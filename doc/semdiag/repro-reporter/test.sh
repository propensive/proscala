# Executable form of README.md, run by bin/proscala-test.
ZFLAG=-Zsemantic-diagnostics

library() { ls "$DIST"/lib/scala-library*.jar | head -1; }
no_xml()  { if printf '%s\n' "$OUTPUT" | grep -q '<diagnostic'; then fail "XML output beside a reporter of the caller's"; fi; }

with_feature() {
  compiles -cp "$COMPILER_CP" -d . Repro.scala
  # the caller's reporter gets the error, still marked up, and no XML is printed
  runs '^errors received: 1$' . Repro "$(library)" supplied $ZFLAG
  printf '%s\n' "$OUTPUT" | grep -q '^markers: yes$' || fail "the message reached the reporter without its markers"
  printf '%s\n' "$OUTPUT" | grep -q '^plain: Found:' || fail "the plain message is not the mismatch"
  no_xml
  # with no reporter of the caller's, the XML reporter is installed as before
  runs '<diagnostic severity="error" kind="TypeMismatch"' . Repro "$(library)" none $ZFLAG
}

without_feature() {
  # without the flag the caller's reporter was never replaced, and nothing is marked up
  compiles -cp "$COMPILER_CP" -d . Repro.scala
  runs '^errors received: 1$' . Repro "$(library)" supplied
  printf '%s\n' "$OUTPUT" | grep -q '^markers: no$' || fail "markers without the flag"
  no_xml
}
