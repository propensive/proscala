# Reproduction: samresult

```
scalac -d . sam.scala
```

Capture checking and separation checking are turned on by the imports. Without
the patch, on an upstream from #27643 on, the two lambdas for the SAM type
`Streamable[String]` fail:

```
-- [E007] Type Mismatch Error: sam.scala:24:2
24 |  json => Stream(emit(json))
   |  ^^^^^^^^^^^^^^^^^^^^^^^^^^
   |Found:    (json: String) -> Stream^{fresh, fresh²}
   |Required: (value: String) ->{monitor} Stream^{fresh³}
   |
   |Note that capability `fresh²` cannot flow into capture set {fresh⁴}.
```

`asClass`, the anonymous class the first lambda stands for, and `asFunction`,
the same lambda for a function type, never failed. With the patch the file
compiles.

`hidden.scala` is the other side of it: a lambda whose result is not fresh,
because it hides the lambda's parameter. It is rejected with the patch and
without, by different checks: upstream's comparison of function types says that
the method's `fresh` "cannot subsume `cell`"; with the patch, separation
checking says, as it does for a method in a class,

```
Separation failure: anonymous function of type (cell: Cell^): Box{...}^{cell}'s result type Box^ hides parameter cell.
The parameter needs to be annotated with consume to allow this.
```
