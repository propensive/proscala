# Reproduction: cleanupsource

`Repro.scala` makes an `InteractiveDriver` and types two sources with it:
`object A`, and then an object with a method which joins `Unit` with `String`.

```
scalac -d . Base.scala Repro.scala
java -cp .:<compiler jars> Repro <scala-library.jar>:<scala3-library.jar>
```

`Base.scala` is `InteractiveDriver` with the arguments it is constructed with;
before upstream #26776 they were different, and `BaseBefore.scala` takes its
place.

Without the patch, as on upstream 3.10.1, the first run leaves `scala.Unit`
with an error for its info, and the second fails an assertion:

```
A is typed, with 0 diagnostics; the info of scala.Unit is an error
B threw java.lang.AssertionError: assertion failed
  at scala.runtime.Scala3RunTime$.assertFailed(Scala3RunTime.scala:13)
  at dotty.tools.dotc.core.TypeOps$.dominators$1(TypeOps.scala:252)
  at dotty.tools.dotc.core.TypeOps$.approximateOr$1(TypeOps.scala:396)
spoiled
```

With it:

```
A is typed, with 0 diagnostics; the info of scala.Unit is as it was
B is typed, with 0 diagnostics
whole
```

[`repro2/`](../repro2/README.md) is the same fault met through the empty
package.
