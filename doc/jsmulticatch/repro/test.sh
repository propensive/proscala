# Executable form of README.md, run by bin/proscala-test.
#
# The program is not linked and run, which needs a Scala.js linker and Node: the
# spec reads the classes which the IR of `Guard` tests the exception against.

# upstream #27294, which made a union in a catch one catch case; before it the
# case was a pattern match, which tested each class
MULTICATCH=371dfd10fe8a6a33e40487551264b60f2b3f5484

tested() { strings 'Guard$.sjsir' | grep -o 'java\.lang\.[A-Za-z]*Exception' | sort -u | tr '\n' ' '; }

setup() {
  # Upstream's compiler is fetched without a Scala.js library to compile against.
  [ -z "${STOCK_CP:-}" ] || skip "needs a Scala.js library, which --stock does not fetch"
  upstream_has $MULTICATCH || skip "before upstream #27294 a union in a catch is a pattern match"
  compiles -scalajs -d . Guard.scala Repro.scala
  echo "tested: $(tested)" >> "$LOG"
}

with_feature() {
  setup
  # each class of the union is tested, and their join is not
  [ "$(tested)" = "java.lang.IndexOutOfBoundsException java.lang.NegativeArraySizeException " ] \
    || fail "expected a test of each class of the union, and found: $(tested)"
}
