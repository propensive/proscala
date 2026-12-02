# Executable form of README.md, run by bin/proscala-test.
ZFLAG=-Zinline-source-maps

smap() { javap -v Main.class 2>/dev/null; }

with_feature() {
  compiles $ZFLAG -d . Util.scala Main.scala
  [ "$(smap | grep -c 'SourceDebugExtension')" -gt 0 ] || fail "Main.class has no SourceDebugExtension"
  [ "$(smap | grep -c 'Util.scala')" -gt 0 ] || fail "Main.class's SMAP does not name Util.scala"

  # the paths in the SMAP are relative to the source root: two checkouts give the same classes
  local root; root="$(pwd -P)"
  mkdir -p one/src two/src one/out two/out
  cp Util.scala Main.scala one/src; cp Util.scala Main.scala two/src
  compiles $ZFLAG -sourceroot "$root/one" -d one/out "$root/one/src/Util.scala" "$root/one/src/Main.scala"
  compiles $ZFLAG -sourceroot "$root/two" -d two/out "$root/two/src/Util.scala" "$root/two/src/Main.scala"
  javap -v -cp one/out Main 2>/dev/null | grep -qx ' *src/Util.scala' || fail "the SMAP does not have src/Util.scala as a path relative to the source root"
  cmp -s one/out/Main.class two/out/Main.class || fail "Main.class differs between two checkouts"
}

without_feature() {
  compiles -d . Util.scala Main.scala
  if smap | grep -q 'SourceDebugExtension'; then fail "Main.class has a SourceDebugExtension without the flag"; fi
}
