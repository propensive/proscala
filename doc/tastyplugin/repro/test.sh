# Executable form of README.md, run by bin/proscala-test.

setup() {
  mkdir -p plugin classes out
  compiles -d plugin Marker.scala
  cp plugin.properties plugin/ && (cd plugin && jar cf ../marker.jar .)
  compiles -d classes Thing.scala
}

from_tasty() { # from_tasty <expectation...> — compile the class again, from its TASTy, with the plugin
  "$@" -from-tasty -Xplugin:marker.jar -d out -classpath classes classes/pkg/Thing.tasty
}

with_feature() {
  setup
  from_tasty compiles
  # the plugin's phase is given the class's tree
  printf '%s\n' "$OUTPUT" | grep -q '^marker: reverse$' || fail "the plugin's phase was not given the class's method"
  [ -f out/pkg/Thing.class ] || fail "no class was written"
}

without_feature() {
  setup
  from_tasty fails_with 'key not found: posttyper'
}
