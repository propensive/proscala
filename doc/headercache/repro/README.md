# Reproduction: headercache

`Repro.scala` types one small file fifty times with an `InteractiveDriver`, a
comment changed at its end each time, as a language server types a file which is
being edited. It then says how many sources `ContextBase.magicHeaderCache`
holds. The map is `private[dotc]`, so the program is in that package.

```
scalac -d . Base.scala Repro.scala
java -cp .:<compiler jars> dotty.tools.dotc.Repro <scala-library.jar>:<scala3-library.jar>
```

`Base.scala` is `InteractiveDriver` with the arguments it is constructed with;
before upstream #26776 they were different, and `BaseBefore.scala` takes its
place.

Without the patch the map has an entry for every version of the file there has
been:

```
sources kept after 2 runs: 2; after 50 runs: 50
grows
```

With the patch it holds the sources of the last run:

```
sources kept after 2 runs: 1; after 50 runs: 1
level
```
