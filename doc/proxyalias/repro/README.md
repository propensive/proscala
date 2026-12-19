# Reproduction: proxyalias

```
scalac -d . widening.scala
```

Capture checking is turned on by the import. Without the patch, on an upstream
from #27643 on:

```
-- [E007] Type Mismatch Error: widening.scala:29:34
29 |def test(x: F64): F64 = x.times(2)
   |                                  ^
   |         Found:    widening$proxy1.Multiplication.type
   |         Required: Mul{type Self = internal.F64^'s1; type Operand = Int}
```

With the patch the file compiles. `widening$proxy1` is the proxy which inlining
`multiplicable` binds its `widening` parameter to; `Multiplication`'s `Self`,
seen through it, is `widening$proxy1.F64`.
