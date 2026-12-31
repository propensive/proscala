# Reproduction: cleanupsource, through the empty package

`Snapshot.scala` is an inline trait, compiled first. `Parser.scala` is a class
which extends it, in a package of its own. `Repro.scala` is a driver which
extends `InteractiveDriver` with a compiler that has `SpecializeInlineTraits`
after the typer and `CookComments` after that, and a program which types
`Parser.scala` with it three times.

```
scalac -experimental -language:experimental.inlineTraits -d lib Snapshot.scala
scalac -d . Repro.scala
java -cp .:<compiler jars> Repro lib:<scala-library.jar> Parser.scala
```

Without the patch the first run leaves an error as the info of the empty
package's symbol, and each run after it fails an assertion:

```
run 1: 0 diagnostics; the empty package's info is an error
run 2: threw java.lang.AssertionError: assertion failed
run 3: threw java.lang.AssertionError: assertion failed
spoiled
```

With it:

```
run 1: 0 diagnostics; the empty package's info is as it was
run 2: 0 diagnostics; the empty package's info is as it was
run 3: 0 diagnostics; the empty package's info is as it was
whole
```

The driver overrides `newCompiler`, which
[interactiverun](../../interactiverun/interactiverun.md) lets it do, so the
reproduction does not compile against upstream's compiler, and there is no
`without_feature`.
