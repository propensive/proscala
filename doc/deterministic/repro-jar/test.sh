# Executable form of README.md, run by bin/proscala-test.
ZFLAG=-Zdeterministic

with_feature() {
  compiles $ZFLAG -d first.jar Pair.scala
  sleep 3   # a zip's times are in units of two seconds
  compiles $ZFLAG -Ybackend-parallelism:4 -d second.jar Pair.scala
  cmp -s first.jar second.jar || fail "two jars of the same classes differ"
  local entries; entries="$(unzip -Z1 first.jar)"
  [ "$(printf '%s\n' "$entries" | head -1)" = 'META-INF/MANIFEST.MF' ] || fail "the manifest is not the first entry: $entries"
  [ "$(printf '%s\n' "$entries" | sed 1d)" = "$(printf '%s\n' "$entries" | sed 1d | LC_ALL=C sort)" ] \
    || fail "the entries are not in the order of their names: $entries"
  runs '^ok$' first.jar demo.Check
}

without_feature() {
  compiles -d first.jar Pair.scala
  sleep 3
  compiles -d second.jar Pair.scala
  ! cmp -s first.jar second.jar || fail "two jars written at different times are the same"
}
