# Reproduction: quotecaps

```
scalac -d . quote.scala
```

Capture checking is turned on by the import. Without the patch, on an upstream
from #27643 on, each quote fails:

```
-- [E007] Type Mismatch Error: quote.scala:6:40
6 |def m(using Quotes): Expr[Cap => Int] = '{ (c: Cap) => 1 }
  |                                        ^^^^^^^^^^^^^^^^^^
  |  Found:    scala.quoted.Expr[(c: Cap) -> Int]
  |  Required: scala.quoted.Expr[Cap^{any} => Int]
```

With the patch the file compiles. `Cap` is a capability class, so the `Cap`
written in the result type captures; the quote's type, taken from the typer, was
read as saying that it does not.
