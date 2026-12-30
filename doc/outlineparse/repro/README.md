# Reproduction: outlineparse

`src/lib/` is a source path of five sources. Three have, in a constructor's
parameter, a form whose parse asked the compiler's definitions for a symbol:
`Empty.scala` has `Object^{}`, `Several.scala` has `Object^{a, b}` and
`Both.scala` has `Named with Sized`. `Plain.scala` has none of them, and
`Legacy.java` is a Java source.

`Use.scala` names a class of each Scala source. `Repro.scala` types it with an
`InteractiveDriver` whose other sources are found on a logical source path, made
of that directory by `LogicalPackagesProvider`, and prints the first line of
each error.

```
scalac -d . Base.scala Repro.scala
java -cp .:<compiler jars> Repro src Use.scala <scala-library.jar>:<scala3-library.jar>
```

`Base.scala` is `InteractiveDriver` with the arguments it is constructed with;
before upstream #26776 they were different, and `BaseBefore.scala` takes its
place. (`-source:3.3` is among the settings because `with` between types is an
error in later versions of the language.)

Without the patch the three sources are left out, and nothing says so:

```
type Empty is not a member of lib
type Several is not a member of lib
type Both is not a member of lib
type Named is not a member of lib
errors: 4
```

With the patch they are found. The Java source still cannot be outlined, and
the provider now says so:

```
Sources which could not be outlined are left out of the source path, and nothing they define will be found:
  src/lib/Legacy.java: java.lang.NullPointerException: Cannot invoke "dotty.tools.dotc.core.Contexts$Context.period()" because "x$1" is null
errors: 0
```

Before upstream #26776 the provider parses in a context of its own, without the
driver's settings, and so warns of the `with` in `Both.scala` as well.
