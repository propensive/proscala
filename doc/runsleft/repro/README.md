# Reproduction: runsleft

Two programs, each of which types a file of two lines again and again with one
`InteractiveDriver`. `Base.scala` is `InteractiveDriver` with the arguments it
is constructed with; before upstream #26776 they were different, and
`BaseBefore.scala` takes its place. Each takes a few seconds.

```
scalac -d . Base.scala Exhaust.scala Left.scala
java -cp .:<compiler jars> Exhaust <scala-library.jar>:<scala3-library.jar> 3
java -cp .:<compiler jars> Left <scala-library.jar>:<scala3-library.jar>
```

`Exhaust.scala` uses nothing the patch adds. It types the file up to the last
run a compiler can number, and then as many times more as its second argument
says, and reports the first three of those which throw. Without the patch, on
an upstream with #27006, where the last is number 65,535, they throw at once,
and the driver is of no further use:

```
typed without diagnostics up to the last run a compiler can number
run 1 after the last: threw java.lang.NullPointerException
run 2 after the last: threw java.lang.AssertionError
run 3 after the last: threw java.lang.AssertionError
```

Before upstream #27006 the last is number 131,071, and a period had a bit to
spare beyond it, so the runs go on, numbered into the sign of the period, for
as many again (give 131075 as the second argument):

```
typed without diagnostics up to the last run a compiler can number
run 131073 after the last: threw java.lang.NullPointerException
```

With the patch each run after the last is refused, and `run` returns no
diagnostics, as it does for any run which met a fatal error:

```
typed without diagnostics up to the last run a compiler can number
the 3 runs after the last threw nothing
```

`Left.scala` types the file for as long as the driver says that it has a run
left, checking that the number falls by one with each, and then twice more.
Without the patch it does not compile: there is no `runsLeft`. With it:

```
runs left at first: 65533, of the 65535 a compiler can number
runs made: as many as were left
with none left, run 1: failed, this compiler has used up its runs: a compiler numbers its runs up to 65535, and a new compiler is needed for another
with none left, run 2: failed, this compiler has used up its runs: a compiler numbers its runs up to 65535, and a new compiler is needed for another
runs left at last: 0
```
