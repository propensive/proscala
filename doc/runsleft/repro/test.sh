# Executable form of README.md, run by bin/proscala-test.

library() { echo "$(ls "$DIST"/lib/scala-library*.jar | head -1):$(ls "$DIST"/lib/scala3-library*.jar | grep -v sjs | head -1)"; }

# upstream #26776 changed the arguments InteractiveDriver is constructed with
base() {
  if upstream_has 96cca47789f07eff564b62bbe21a4787c9c87949
  then echo Base.scala
  else echo BaseBefore.scala
  fi
}

with_feature() {
  compiles -d . "$(base)" Exhaust.scala Left.scala
  # the runs after the last are refused, and nothing is thrown
  runs '^the 3 runs after the last threw nothing$' . Exhaust "$(library)" 3
  # the driver says how many runs it has left, and is right
  runs '^runs left at last: 0$' . Left "$(library)"
  for line in \
    'runs left at first: [0-9]+, of the [0-9]+ a compiler can number' \
    'runs made: as many as were left' \
    'with none left, run 1: failed, this compiler has used up its runs: .*' \
    'with none left, run 2: failed, this compiler has used up its runs: .*'
  do printf '%s\n' "$OUTPUT" | grep -Eqx "$line" || fail "not shown: $line"
  done
}

without_feature() {
  compiles -d . "$(base)" Exhaust.scala
  # A run throws from the typer: the one after the last, since upstream #27006. Before
  # it a period kept a bit more than the number it allowed a run, and the runs went on
  # for as many again.
  if upstream_has f03673ce93658842f1fe8361ded7c9ccbb8d5e71
  then runs '^run 1 after the last: threw java\.lang\.NullPointerException$' . Exhaust "$(library)" 3
  else runs '^run 131073 after the last: threw java\.lang\.NullPointerException$' . Exhaust "$(library)" 131075
  fi
  fails_with 'value runsLeft is not a member of' -d . "$(base)" Left.scala
}
