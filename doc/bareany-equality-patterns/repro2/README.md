# Reproduction: bareany-equality-patterns under capture checking

One file, with capture checking turned on by its import:

```
scalac -Zbare-patterns colours.scala
```

It compiles. On an upstream from #27643 on, where capture checking runs straight
after PostTyper and so meets patterns before the pattern matcher has translated
them, the patch as it was before issue 132 crashed here:

```
error while rechecking colour match ...
java.lang.AssertionError: assertion failed
    at dotty.tools.dotc.typer.Applications$UnapplyArgs.argTypes(Applications.scala:304)
    at dotty.tools.dotc.transform.Recheck$Rechecker.unapplyArgTypes(Recheck.scala:619)
```

The pattern `Colours.red` is, under the flag, the closure which compares it with
the scrutinee: an `UnApply` whose function is the closure's `apply`, with no
sub-patterns. `Recheck` took it for an extractor and asked `UnapplyArgs` for the
types of its sub-patterns, which asserts that an extractor is called `unapply`
or `unapplySeq`.

`colours.scala` is the test the patch adds at
`tests/pos-custom-args/captures/barepatterns.scala`, with the language import
the test directory otherwise supplies.
