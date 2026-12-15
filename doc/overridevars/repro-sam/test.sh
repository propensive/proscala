# Executable form of README.md, run by bin/proscala-test.

with_feature() {
  compiles -scalajs -d . repro.scala
  compiles -d . repro.scala
}

without_feature() {
  # Upstream's compiler is fetched without a Scala.js library to compile against;
  # ../repro shows the same fault on the JVM.
  [ -z "${STOCK_CP:-}" ] || skip "needs a Scala.js library, which --stock does not fetch"
  # From upstream #27643 no platform expands a lambda before capture checking, so
  # this form no longer fails anywhere; ../repro still does.
  ! upstream_has ee3246d66707bd1338983569cacd7425515c74e0 || skip "upstream #27643 checks a lambda before any platform expands it"
  fails_with 'error overriding method text in trait Inspectable' -scalajs -d . repro.scala
  compiles -d . repro.scala
}
