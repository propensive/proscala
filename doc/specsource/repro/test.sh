# Executable form of README.md, run by bin/proscala-test.

GENERATED='Cell$$sp$scala$Char$scala$Float.class Cell$$sp$scala$Char$scala$Float.tasty
           Cell$impl$scala$Char$scala$Float.class Cell$impl$scala$Char$scala$Float.tasty'

# Each module is compiled in a directory of its own, where the library's source is not
build() {
  mkdir lib a b a/out b/out
  compiles -experimental -d lib lib.scala
  mv a.scala a && mv b.scala b
  (cd a && compiles -experimental -cp ../lib -d out a.scala) || fail "a.scala did not compile"
  (cd b && compiles -experimental -cp ../lib -d out b.scala) || fail "b.scala did not compile"
  for file in $GENERATED; do
    [ -e "a/out/$file" ] || fail "expected a/out/$file"
    [ -e "b/out/$file" ] || fail "expected b/out/$file"
  done
}

with_feature() {
  build
  for file in $GENERATED; do
    cmp -s "a/out/$file" "b/out/$file" || fail "$file differs between the two modules"
  done
  javap -cp a/out 'Cell$impl$scala$Char$scala$Float' | grep -q 'Compiled from "lib.scala"' ||
    fail "the generated class is not compiled from lib.scala"
}

without_feature() {
  # Upstream places the class in the file which asked for it
  build
  for file in $GENERATED; do
    ! cmp -s "a/out/$file" "b/out/$file" || fail "$file is the same in the two modules"
  done
  javap -cp a/out 'Cell$impl$scala$Char$scala$Float' | grep -q 'Compiled from "a.scala"' ||
    fail "the generated class is not compiled from a.scala"
}
