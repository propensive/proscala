# Executable form of README.md, run by bin/proscala-test.

FILES="a/app/Show.tasty p/app/Plain.tasty"

setup() {
  mkdir -p a p b
  compiles -Yexplicit-nulls -d a Show.scala
  compiles -d p Plain.scala
}

same() { cmp -s 'a/app/Show$.class' 'b/app/Show$.class'; }

with_feature() {
  setup
  fails_with 'compiled with different values of -Yexplicit-nulls: off in p/app/Plain.tasty, on in a/app/Show.tasty' \
    -from-tasty -d b -classpath a:p $FILES
  # An option given on the command line is not taken from the files
  compiles -from-tasty -Yexplicit-nulls -d b -classpath a:p $FILES
  same || fail "Show recompiled with -Yexplicit-nulls is not the original"
  compiles -from-tasty -Yexplicit-nulls:false -d b -classpath a:p $FILES
  ! same || fail "expected Show recompiled with -Yexplicit-nulls:false to differ"
}

without_feature() {
  setup
  # Stock Scala recompiles both as the run's options say, and says nothing
  compiles -from-tasty -d b -classpath a:p $FILES
}
