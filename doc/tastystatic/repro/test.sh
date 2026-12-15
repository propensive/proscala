# Executable form of README.md, run by bin/proscala-test.

setup() {
  # Upstream's compiler is fetched without a Scala.js library to compile against.
  [ -z "${STOCK_CP:-}" ] || skip "needs a Scala.js library, which --stock does not fetch"
  mkdir -p a b
  compiles -scalajs -d a Reason.scala
}

with_feature() {
  setup
  compiles -scalajs -from-tasty -classpath a -d b a/app/Reason.tasty
  [ -f 'b/app/Reason$.sjsir' ] || fail "expected b/app/Reason\$.sjsir to be written"
}

without_feature() {
  setup
  fails_with 'Assignment to static member app\.Reason\$\.OutOfRange not supported' -scalajs -from-tasty -classpath a -d b a/app/Reason.tasty
}
