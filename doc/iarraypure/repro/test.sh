# Executable form of README.md, run by bin/proscala-test.
ZFLAG=-Zpure-iarrays

with_feature() {
  compiles $ZFLAG -language:experimental.separationChecking -Ycc-new repro.scala
}

without_feature() {
  # Upstream a92b1fad8e ("Don't reveal opaque aliases when adding implied capture sets")
  # no longer gives the result of an `IArray` factory a capture set of its own
  if upstream_has a92b1fad8ec5515523064e273937d2029cfee5f6; then
    compiles -language:experimental.separationChecking -Ycc-new repro.scala
  else
    fails_with 'Found: +IArray\[Int\]\^\{any\}' -language:experimental.separationChecking -Ycc-new repro.scala
  fi
}
