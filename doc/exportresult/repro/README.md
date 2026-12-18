# Reproduction: exportresult

```
scalac -d . repro.scala
```

Capture checking is turned on by the import. Without the patch both exports
fail, each reported on its name in the `export` clause:

```
-- [E007] Type Mismatch Error: repro.scala:9:12
9 |export lib.{make, makeInline}
  |            ^
  |Found:    Ref[() ->{any} Unit]
  |Required: Ref[() ->{any²} Unit]
  |
  |Note that capability `any²` cannot flow into capture set {any}.
  |
  |The error occurred for a synthesized tree:  lib.make()
```

(Before upstream #27643 only `make`'s does: an inline method's forwarder was not
checked.) With the patch the file compiles.
