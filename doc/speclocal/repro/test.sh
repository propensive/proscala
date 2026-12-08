# Executable form of README.md, run by bin/proscala-test.

# Upstream #27648 let an anonymous class of a specialized trait have members and
# parents of its own; before it, mixed.scala is refused.
richer_anonymous_classes() { upstream_has 301b5ef2e5e37aa85b414a57e3f43628730c48a6; }

# fails_at_runtime <main> <method> — running <main> must end in an AbstractMethodError for <method>
fails_at_runtime() {
  echo "\$ java $1" >> "$LOG"
  set +e; OUTPUT="$(java -cp ".:$JAVA_CP" "$1" 2>&1)"; STATUS=$?; set -e
  printf '%s\n' "$OUTPUT" >> "$LOG"
  [ "$STATUS" != 0 ] || fail "expected $1 to fail when run"
  printf '%s\n' "$OUTPUT" | grep -Eq "AbstractMethodError.*'abstract $2\(\)' of interface Holder" \
    || fail "expected an AbstractMethodError for $2()"
}

with_feature() {
  compiles -experimental -nowarn -d . local.scala
  runs '^9$' . Test
  if richer_anonymous_classes; then
    compiles -experimental -nowarn -d . mixed.scala
    runs '^7$' . Mixed
  fi
}

without_feature() {
  # Upstream compiles each file, and the program fails when it runs
  compiles -experimental -nowarn -d . local.scala
  fails_at_runtime Test 'int first'
  if richer_anonymous_classes; then
    compiles -experimental -nowarn -d . mixed.scala
    fails_at_runtime Mixed 'long first'
  fi
}
