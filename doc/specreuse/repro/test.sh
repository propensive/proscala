# Executable form of README.md, run by bin/proscala-test.

SHARED='Cell$$sp$scala$Char$scala$Float.class Cell$impl$scala$Char$scala$Float.class'
NEW='Cell$$sp$scala$Int$scala$Float.class Cell$impl$scala$Int$scala$Float.class'

build() {
  mkdir lib use
  compiles -experimental -d lib lib.scala
  compiles -experimental -cp lib -d use use.scala
  for class in $SHARED; do [ -e "lib/$class" ] || fail "expected lib/$class"; done
  for class in $NEW; do [ -e "use/$class" ] || fail "expected use/$class"; done
}

with_feature() {
  build
  for class in $SHARED; do [ ! -e "use/$class" ] || fail "use/$class was generated again"; done
  runs '^true$' lib:use Test
  runs '^3$' lib:use Test
}

without_feature() {
  # Upstream generates the library's specialization a second time
  build
  for class in $SHARED; do [ -e "use/$class" ] || fail "expected a second use/$class"; done
}
