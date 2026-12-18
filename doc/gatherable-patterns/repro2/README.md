# Reproduction: gatherable-patterns under capture checking

One file, with capture checking turned on by its import:

```
scalac -Zgatherable-patterns -Zspreadable-varargs -experimental rest.scala
```

It compiles. On an upstream from #27643 on, where capture checking runs straight
after PostTyper and so meets patterns before the pattern matcher has translated
them, the patch as it was before issue 132 crashed here:

```
error while rechecking call match ...
java.lang.AssertionError: assertion failed
    at dotty.tools.dotc.typer.Applications$UnapplyArgs.argTypes(Applications.scala:304)
    at dotty.tools.dotc.transform.Recheck$Rechecker.unapplyArgTypes(Recheck.scala:619)
    at dotty.tools.dotc.transform.Recheck$Rechecker.recheckUnApply(Recheck.scala:531)
```

`named` binds the rest of `Call`'s sequence by name, so the pattern for it is the
closure which gathers it, an `UnApply` whose function is the closure's `apply`.
`Recheck` took it for an extractor and asked `UnapplyArgs` for the types of its
sub-patterns, which asserts that an extractor is called `unapply` or
`unapplySeq`. `wildcard`, with `_*`, has no such pattern and always compiled.

`rest.scala` is the test the patch adds at
`tests/pos-custom-args/captures/gatherable-patterns.scala`, with the language
import the test directory otherwise supplies.
