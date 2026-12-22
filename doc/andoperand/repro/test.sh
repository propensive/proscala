# Executable form of README.md, run by bin/proscala-test.
#
# The bug is time, so the spec compares two compilations on the same machine:
# Slow.scala, and Fast.scala, which is the same file with the alias as the plain
# union. Unpatched, typer takes ten to twenty times as long on the first.

typer_ms() { # typer_ms <file> — the milliseconds -Yprofile-enabled reports for typer
  mkdir -p "out-$1"
  _scalac -experimental -Yprofile-enabled -d "out-$1" "$1"
  [ "$STATUS" = 0 ] || fail "expected to compile: $1"
  local ns; ns="$(printf '%s\n' "$OUTPUT" | sed -nE 's/^typer,run ns = ([0-9]+),.*/\1/p' | head -1)"
  [ -n "$ns" ] || fail "no time for typer in the output of -Yprofile-enabled"
  echo $(( ns / 1000000 ))
}

times() { # sets $slow and $fast; Fast.scala is compiled twice and the longer time kept
  local again
  fast="$(typer_ms Fast.scala)"; slow="$(typer_ms Slow.scala)"; again="$(typer_ms Fast.scala)"
  [ "$again" -le "$fast" ] || fast="$again"
  echo "typer: Slow.scala ${slow}ms, Fast.scala ${fast}ms" >> "$LOG"
}

with_feature() {
  times
  [ "$slow" -lt $(( 4 * fast )) ] || fail "typer took ${slow}ms on Slow.scala, and ${fast}ms on Fast.scala"
}

without_feature() {
  times
  [ "$slow" -gt $(( 4 * fast )) ] || fail "expected Slow.scala to be slow: typer took ${slow}ms on it, and ${fast}ms on Fast.scala"
}
