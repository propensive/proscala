# Executable form of README.md, run by bin/proscala-test.
ZFLAG=-Zdeterministic

declared="romeo juliet mercutio tybalt benvolio paris capulet montague escalus laurence nurse balthasar"

# builds <option>...: compile Verona.scala and Knot.scala in each of six fresh JVMs, every one of
# them compiling other sources on other threads at the time, into run1 ... run6
builds() {
  for run in 1 2 3 4 5 6; do
    java -cp "$JAVA_CP" Harness.java "run$run" "$@" >"run$run.log" 2>&1 \
      || fail "compiling in a busy JVM failed: $(cat "run$run.log")"
  done
}

# forwarders <run>: Mantua's forwarders, in the order the class file has them
forwarders() {
  javap -p -cp "$1" 'demo.Mantua$' | grep -oE '[a-z]+\(' | tr -d '(' \
    | grep -wE "$(printf '%s' "$declared" | tr ' ' '|')" | tr '\n' ' ' | sed 's/ $//'
}

with_feature() {
  builds $ZFLAG
  [ "$(forwarders run1)" = "$declared" ] \
    || fail "the forwarders are not in the order of their declarations: $(forwarders run1)"
  for run in 2 3 4 5 6; do
    diff -r run1 "run$run" >/dev/null \
      || fail "two JVMs gave different output: $(diff -rq run1 "run$run" | tr '\n' ' ') $(forwarders run1) / $(forwarders "run$run")"
  done
}

without_feature() {
  builds
  # Upstream #27767 (on main, in the 3.11 cycle) sorts the forwarders by name: one order
  # every time, but not the order of the declarations
  if upstream_has fc7a284ad6906b858f4d3631d401b759ee14a936; then
    local named; named="$(printf '%s\n' $declared | LC_ALL=C sort | tr '\n' ' ' | sed 's/ $//')"
    [ "$(forwarders run1)" = "$named" ] \
      || fail "the forwarders are not in the order of their names: $(forwarders run1)"
    for run in 2 3 4 5 6; do
      cmp -s 'run1/demo/Mantua$.class' "run$run/demo/Mantua\$.class" \
        || fail "two JVMs gave different forwarders: $(forwarders run1) / $(forwarders "run$run")"
    done
    return 0
  fi
  for run in 2 3 4 5 6; do
    cmp -s 'run1/demo/Mantua$.class' "run$run/demo/Mantua\$.class" || return 0
  done
  fail "six JVMs gave the forwarders in one order: $(forwarders run1)"
}
