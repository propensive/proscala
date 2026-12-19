# Reproduction: bynamecapset

```
scalac -d . lib.scala
scalac -cp . -d . use.scala
```

Two runs: the methods must be read from TASTy. Capture checking is turned on by
the import. Without the patch, on an upstream from #27643 on, both calls fail:

```
-- [E007] Type Mismatch Error: use.scala:8:20
8 |  lib.either(ref.set())(_ => ref.set())
  |             ^^^^^^^^^
  |             Found:    () ?->{ref} Unit
  |             Required: () ?-> Unit
  |
  |             Note that capability `ref` cannot flow into capture set {}.
```

With the patch both files compile, as they do in one run with or without it.
