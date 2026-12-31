# Reproduction: replacedsource

`Repro.scala` types two sources in turn with one `InteractiveDriver`, sixty
runs in all, a comment changed at the end of each, as two documents being
edited are. Each is an object with a nested class of 300 methods, and one
method which takes the other's class.

```
scalac -d . Base.scala Repro.scala
java -cp .:<compiler jars> Repro <scala-library.jar>:<scala3-library.jar>
```

`Base.scala` is `InteractiveDriver` with the arguments it is constructed with;
before upstream #26776 they were different, and `BaseBefore.scala` takes its
place.

It prints whether the symbol of `A.Item`, as the fourth run made it, could be
collected at the end, and what the driver holds after a full collection, after
the thirtieth run and after the last. Without the patch every version is still
held, about 3 MB for each:

```
of the 4th run, the symbol of A.Item was still held
held after 30 runs: 131 MB; after 60 runs: 227 MB
grows
```

With the patch only the last of each is:

```
of the 4th run, the symbol of A.Item was collected
held after 30 runs: 42 MB; after 60 runs: 42 MB
level
```
