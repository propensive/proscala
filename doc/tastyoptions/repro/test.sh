# Executable form of README.md, run by bin/proscala-test.

ZFLAG=-Zrecorded-options

recompile() { # recompile <dir> <expectation...> — from the TASTy in <dir>, with no option of the original's
  local dir="$1"; shift
  mkdir -p b
  "$@" -from-tasty -d b -classpath "$dir" "$dir/app/Show.tasty" "$dir/app/Show\$package.tasty"
}

with_feature() {
  mkdir -p a
  compiles $ZFLAG -experimental -d a Show.scala
  recompile a compiles
  runs '^preview$' b app.Show
}

without_feature() {
  mkdir -p a
  compiles -experimental -d a Show.scala
  recompile a fails_with 'Experimental definition may only be used under experimental mode'
}
