# Reproduction: jsmulticatch

A `catch` with one case, for a union of two exception classes, compiled for
Scala.js:

```
scalac -scalajs -d . Guard.scala Repro.scala
```

linked, and run on Node. `Repro` throws each of the two exceptions, and then
an `IllegalStateException`, which is neither. Without the patch all three are
caught:

```
caught
caught
caught
```

because the case tests for `RuntimeException`, the join of the two classes.
With the patch, as on the JVM with or without it:

```
caught
caught
not caught
```

`test.sh` does not link the program. It reads the IR of `Guard`, which names
the classes the exception is tested against: `IndexOutOfBoundsException` and
`NegativeArraySizeException` with the patch, and `RuntimeException` alone
without it.

The Scala.js library is on the classpath of the fork's `scalac`; with another
compiler, name `scala3-library_sjs1`, `scalajs-library` and
`scalajs-scalalib` on the classpath.
