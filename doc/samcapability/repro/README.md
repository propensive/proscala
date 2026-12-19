# Reproduction: samcapability

```
scalac -d . sink.scala
scala -cp . run
```

Capture checking is turned on by the import. Without the patch, on an upstream
from #27643 on, the lambda for the refined SAM type fails:

```
-- [E007] Type Mismatch Error: sink.scala:12:42
12 |  val sink: Sink { type Self = String } = (_, event) => events += event
   |                                          ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^
   |   Found:    (_$1: Int, event: () ?=> String) -> Unit
   |   Required: (level: Int, event²: () ?=> Sink.this.Self) ->'s1 Unit
```

`Sink.this.Self` is the parameter's type as it is written in the trait: the
refinement `type Self = String` was never applied. With the patch the file
compiles, and the program prints `started`.

`leak.scala` shows that the comparison is still made. Its lambda declares a
pure parameter where the method takes one capturing `C`, and is rejected with
the patch and without; with it, the method is the one of the refined type:

```
Found:    (f: () -> Unit) -> () ->'s1 Unit
Required: (f: () ->{C} Unit) ->'s2 () -> Unit
```
