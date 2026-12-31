# Reproduction: interactiverun-stoppedrun

`Repro.scala` is a driver which extends `InteractiveDriver`, and two sources of
three lines: `B` names a member of `A`. Its compiler's typer stops a run when
told to, after the source's definitions have been entered in their package and
before any is typed, by calling `cancel` or by throwing.

```
scalac -d . Base.scala Repro.scala
java -cp .:<compiler jars> Repro <scala-library.jar>:<scala3-library.jar>
```

`Base.scala` is `InteractiveDriver` with the arguments it is constructed with;
before upstream #26776 they were different, and `BaseBefore.scala` takes its
place.

Without the patch, `B` is given an error it does not have once a run of `A`
has been stopped, until `A` is typed again to its end; and the driver's context
cannot be asked for `A`:

```
-- a run of A stopped by: cancel
1. A, to its end: finished; errors: []
2. B:             finished; errors: []
3. A, stopped:    Cancelled
   in the driver's context, A.a is: threw java.lang.AssertionError: assertion failed: denotation object A invalid in run 4. ValidFor: Period(5.1-5)
4. B again:       finished; errors: [line 3: unspecified error]
5. A, to its end: finished; errors: []
6. B again:       finished; errors: []
…
unsound
```

With it:

```
-- a run of A stopped by: cancel
1. A, to its end: finished; errors: []
2. B:             finished; errors: []
3. A, stopped:    Cancelled
   in the driver's context, A.a is: => Int
4. B again:       finished; errors: []
5. A, to its end: finished; errors: []
6. B again:       finished; errors: []
-- a run of A stopped by: throw
1. A, to its end: finished; errors: []
2. B:             finished; errors: []
3. A, stopped:    threw java.lang.IllegalStateException: thrown after indexing
   in the driver's context, A.a is: => Int
4. B again:       finished; errors: []
5. A, to its end: finished; errors: []
6. B again:       finished; errors: []
sound
```

The driver overrides `newCompiler` and calls `cancel` and `compile`, which
[interactiverun](../../interactiverun/interactiverun.md) adds, so the
reproduction does not compile against upstream's compiler, and there is no
`without_feature`.
