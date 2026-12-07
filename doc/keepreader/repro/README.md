# Reproduction: keepreader

One file, compiled with `-experimental`; it turns capture checking and
separation checking on with language imports.

    scalac -experimental frozen.scala

`frozen` has the capture set `{}`, so it may call neither of `Bits`'s update
methods. Without the patch — upstream 3.9.0, 3.10.0 and 3.10.1; upstream fixed
it in #27528, which is in 3.10.2-RC1 — only the first call is refused:

```
-- Error: frozen.scala:18:9
18 |  frozen.set(1)    // rejected, as it should be
   |  ^^^^^^^^^^
   |  Cannot call update method set of frozen
   |  since its capture set {} of value frozen is read-only.
1 error found
```

With the patch both are:

```
-- Error: frozen.scala:19:9
19 |  frozen.add("")   // accepted without the patch
   |  ^^^^^^^^^^
   |  Cannot call update method add of frozen
   |  since its capture set {} of value frozen is read-only.
2 errors found
```

The two methods differ only in that `add`'s signature names the class's type
parameter.
