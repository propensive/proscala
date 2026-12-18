# Reproduction: closureparams

```
scalac -d . closure.scala
```

Capture checking is turned on by the import. Without the patch, on an upstream
from #27643 on, both closures fail:

```
-- [E007] Type Mismatch Error: closure.scala:29:20
29 |    readings.each: (kind, reading) =>
   |                    ^
   |Found:    (x$1: (String, Box[(origin^{any}, Cap^{any}) -> Any]^'s1)) ->'s2 String
   |Required: (m.Operand) => String
   |
   |Note that capability `any` cannot flow into capture set {}.
```

(Without `dependbound`'s part as well, the failure is the earlier one that a
type argument "does not conform to lower bound".) With the patch the file
compiles.

`each` takes a function from `m.Operand`, a type member of the `Mappable`
instance found for the list; the instance's type arguments are inferred, so the
parameter type expected of the closure has capture set variables, and nothing
was copied from it before the body bound `reading`.
