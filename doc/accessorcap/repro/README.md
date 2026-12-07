# Reproduction: accessorcap

Three files. `library.scala` is compiled first, on its own; the other two are
compiled against it. All with

    F="-experimental -language:experimental.inlineTraits -language:experimental.captureChecking -language:experimental.separationChecking"

    scalac $F -d lib library.scala
    scalac $F -cp lib -d a tests.scala                 # compiles
    scalac $F -cp lib -d b second.scala tests.scala    # fails without the patch
    scalac $F -cp lib -d c tests.scala second.scala    # fails without the patch

`library.scala` has a mutable class `Bits` whose state is a constructor
parameter, with a `freeze` which consumes it, and a test framework in
miniature. `tests.scala` has two tests, each making a `Bits`; the second
freezes its own. `second.scala` does the same in a plain method; neither file
refers to the other.

Without the patch — upstream from 3.10.0 on — each file compiles alone, and
together the one which comes second is refused:

```
-- [E223] CaptureChecking Error: tests.scala:14:31
14 |      val frozen = Bits.freeze(bits)
   |                               ^^^^
   |Reference `any` is not included in the allowed capture set {}
   |of the enclosing object Tests in package app.
   |
   |External uses should be declared explicitly with a uses clause in object Tests:
   |
   |    uses any
   |
   |where:    any is a root capability classified as Unscoped in the type of value words
```

and with the files in the other order the same error is at `second.scala:10:29`.
With the patch all four commands compile.
