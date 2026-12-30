# Reproduction: stalechain

`Repro.scala` types one file thirty times with an `InteractiveDriver`, a comment
changed at its end each time, as a language server types a file which is being
edited. The file defines an object with a nested class of 300 methods;
`src/proj/Other.scala`, on the driver's source path, names that class in a
signature.

```
scalac -d . Base.scala Repro.scala
java -cp .:<compiler jars> Repro src <scala-library.jar>:<scala3-library.jar>
```

`Base.scala` is `InteractiveDriver` with the arguments it is constructed with;
before upstream #26776 they were different, and `BaseBefore.scala` takes its
place.

It prints whether the nested class's symbol, and the symbol of one of its
methods, as the third run made them, could be collected at the end; and what
the driver holds after a full collection, after the tenth run and after the
last. Without the patch every version is still held, about 3 MB for each:

```
of the third run, collected: the class's symbol false, a method's symbol false
held after 10 runs: 64 MB; after 30 runs: 129 MB
grows
```

With the patch only the last is:

```
of the third run, collected: the class's symbol true, a method's symbol true
held after 10 runs: 38 MB; after 30 runs: 39 MB
level
```
