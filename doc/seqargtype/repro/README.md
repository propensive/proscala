# Reproduction: seqargtype

```
scalac -d . spread.scala
scala -cp . run
```

Capture checking is turned on by the import. Without the patch, on an upstream
from #27643 on, the sequence argument is rejected:

```
-- [E007] Type Mismatch Error: spread.scala:17:7
17 |  join(parts*)
   |       ^^^^^^
   |Found:    (Buf^{any.rd})*
   |Required: (Buf^{})*
   |Note that capability `any.rd` cannot flow into capture set {}.
```

though `parts` is a `Seq[Buf^{}]`, and `val checked: Seq[Data] = parts` is
accepted. With the patch the file compiles, and the program prints `joined 0`.
