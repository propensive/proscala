# Executable form of README.md, run by bin/proscala-test.
ZFLAG=-Zunboxed-pure-types

with_feature() {
  compiles $ZFLAG -language:experimental.captureChecking -d . pure-type-inline-box.scala
  compiles $ZFLAG -language:experimental.captureChecking -d . pure-tuple-typemember-box.scala
}

without_feature() {
  # The empty capture set came of cc.Setup mapping a type twice; upstream #27730 (on
  # main, in the 3.11 cycle) maps it once, and the file compiles there without the flag.
  if upstream_has ec90b73676854266ff0168939d8d9119cc378065; then
    compiles -language:experimental.captureChecking -d . pure-type-inline-box.scala
  else
    fails_with 'Text is a pure type, it makes no sense to add a capture set to it' \
      -language:experimental.captureChecking -d . pure-type-inline-box.scala
  fi
  # The variable a pure tuple gets without the flag no longer breaks the override in the
  # fork: overridevars, which is always on, unifies it. Upstream's compiler still rejects it.
  if [ -n "${STOCK_CP:-}" ]; then
    fails_with 'type Form = \(Pounds, Stones\)\^.s1\}\): String has incompatible type' -language:experimental.captureChecking -d . pure-tuple-typemember-box.scala
  else
    compiles -language:experimental.captureChecking -d . pure-tuple-typemember-box.scala
  fi
}
