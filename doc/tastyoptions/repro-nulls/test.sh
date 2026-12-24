# Executable form of README.md, run by bin/proscala-test.

# From upstream's "Implement safe universal methods under -Yexplicit-nulls",
# `toString` on a value which may be null is compiled to `Objects.toString`
# under explicit nulls, which a run of the program shows. Before it, explicit
# nulls changes only code which behaves the same.
SAFE_TOSTRING=91e5be69aa9fa6c97c408d9eaa7e875a6d842dab

setup() {
  mkdir -p a b
  compiles -Yexplicit-nulls -d a Show.scala
  compiles -from-tasty -d b -classpath a a/app/Show.tasty
}

with_feature() {
  setup
  cmp -s 'a/app/Show$.class' 'b/app/Show$.class' || fail "the recompiled class is not the original"
  if upstream_has $SAFE_TOSTRING; then
    runs '^null$' a app.Show
    runs '^null$' b app.Show
  fi
}

without_feature() {
  upstream_has $SAFE_TOSTRING || skip "before upstream's safe toString, explicit nulls changes no behaviour a run can show"
  setup
  runs '^null$' a app.Show
  runs '^thrown$' b app.Show
}
