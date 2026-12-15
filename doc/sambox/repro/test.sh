# Executable form of README.md, run by bin/proscala-test.

with_feature() {
  compiles -scalajs -language:experimental.captureChecking -d . repro.scala
  if upstream_has ee3246d66707bd1338983569cacd7425515c74e0; then
    compiles -language:experimental.captureChecking -d . repro.scala
  fi
}

without_feature() {
  if upstream_has ee3246d66707bd1338983569cacd7425515c74e0; then
    # the lambda is checked in place, on every platform
    fails_with 'cannot flow into capture set \{any\}' -language:experimental.captureChecking -d . repro.scala
  else
    fails_with 'Found: +Object with Source \{\.\.\.\}' -scalajs -language:experimental.captureChecking -d . repro.scala
  fi
}
