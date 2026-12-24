# Reproduction: tastyoptions, explicit nulls

Explicit nulls needs no flag: upstream already records it, as the
`EXPLICITNULLSattr` attribute of every TASTy file, and the patch applies it.

```
scalac -Yexplicit-nulls -d a Show.scala
scala -classpath a app.Show                                       # null
scalac -from-tasty -d b -classpath a a/app/Show.tasty
scala -classpath b app.Show                       # null with the patch; thrown without
```

Under explicit nulls a call of `toString` on a value which may be `null` is
compiled to `Objects.toString(value)`, and otherwise to `value.toString()`. So
the program compiled from source prints `null`, and recompiled from its TASTy
by stock Scala, without the option, it throws a `NullPointerException` (which it
catches, and prints `thrown`).

That is so from Scala 3.10. On 3.9 explicit nulls changes generated code only
where both forms behave alike — `first` wraps its arguments' array by a
different method — so there the test compares the class files: with the patch
`b/app/Show$.class` is `a/app/Show$.class`, byte for byte.
