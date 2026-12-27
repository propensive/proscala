# Executable form of README.md, run by bin/proscala-test.

library() { echo "$(ls "$DIST"/lib/scala-library*.jar | head -1):$(ls "$DIST"/lib/scala3-library*.jar | grep -v sjs | head -1)"; }

setup() {
  [ -z "${STOCK_CP:-}" ] || skip "needs the staging library, which --stock does not fetch"
  mkdir -p plugin out
  compiles -d plugin Marker.scala
  cp plugin.properties plugin/ && (cd plugin && jar cf ../marker.jar .)
  compiles -d . Staged.scala
}

with_feature() {
  setup
  # the plugin's phase is given the quote's tree, and the quote runs
  runs '^cba$' . Staged out -Xplugin:marker.jar -classpath "$(library)"
  printf '%s\n' "$OUTPUT" | grep -q '^marker: apply$' || fail "the plugin's phase was not given the staged method"
  [ -f 'out/Generated$Code$From$Quoted.class' ] || fail "no class was written for the quote"
}
