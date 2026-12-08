# Reproduction: specsuper

One file, compiled with `-experimental`:

    scalac -experimental holder.scala

`holder.scala` declares an abstract class `Base[A]`, a specialized inline trait
`Holder[A: Specialized]` which extends it, and a class `IntHolder` of
`Holder[Int]`.

Without the patch — upstream 3.10.0 and later — the compiler crashes in the
backend:

```
java.lang.AssertionError: assertion failed: Invalid interfaces in LHolder$$sp$scala$Int;: List(LHolder;, LBase;)
	at dotty.tools.backend.jvm.ClassBType.checkInfoConsistency(BTypes.scala:692)
```

With the patch it compiles, and `Test` prints

    1 int

— the value read through `Base[Int]`, and the return type of `IntHolder`'s
specialized `first`.

Make `Base` a trait and the file compiles without the patch too.
