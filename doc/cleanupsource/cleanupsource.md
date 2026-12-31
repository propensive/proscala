# Give an error only to a definition of the source when an interactive driver cleans up after a run

Stops `InteractiveDriver` replacing the info of a symbol which no source defines, such as `scala.Unit` or the empty package, with an error after a run, which left it unusable for as long as the driver lived.

Always on: it turns a failed assertion into a run.

## Context

An `InteractiveDriver` keeps one compiler, and the tree of each file it has
typed, from run to run. A symbol in a kept tree which was never completed still
has its *completer*, and the completer the typer gives a definition of a source
holds the context it was made in, and through that the whole run. So after each
run the driver walks the tree and puts an error in place of a completer:

```scala
private def cleanup(tree: tpd.Tree)(using Context): Unit = {
  ...
      tree.foreachSubTree { t =>
        if (t.symbol.exists && t.hasType) {
          if (!t.symbol.isCompleted) t.symbol.info = UnspecifiedErrorType
```

That is right for a definition of the source, which the next run types anew.
It was applied to every subtree with a symbol, though, a reference as much as
a definition, and so to symbols which belong to no source. Those are made once
and shared by every run, and the error was then their info for good. Two were
met.

**`scala.Unit`.** The tree of every constructor has `Unit` for the type of its
result. `Unit` is loaded lazily, and nothing in `object A` completes it. A new
driver which types that first leaves `Unit` with an error for its info and no
base classes; a later run which joins `Unit` with another type, as
`if x then () else ""` does, fails:

```
java.lang.AssertionError: assertion failed
  at dotty.tools.dotc.core.TypeOps$.dominators$1(TypeOps.scala:252)
  at dotty.tools.dotc.core.TypeOps$.approximateOr$1(TypeOps.scala:396)
```

A first source which itself writes `Unit` or `()` completes the class, and the
driver is then sound. So whether a driver was spoiled depended on which source
it happened to type first: of the seven sources of Soundness's `exegesis.core`,
two spoil it and five do not. Upstream 3.10.1 does the same.

**The empty package.** Since upstream #27612, `SpecializeInlineTraits` makes
the tree of a unit with a specialization of an inline trait again, within a
clause for the empty package:

```scala
cpy.PackageDef(pkg)(Ident(defn.EmptyPackageVal.namedType), ...)
```

In a driver which has typed nothing in the empty package, nothing has
completed it. With the error for its info it has no module class, and the next
run fails where `MegaPhase.transformTree` takes that class for the owner of
the package clause. The stock `InteractiveCompiler` stops before that phase; a
driver which supplies its own compiler, as
[interactiverun](../interactiverun/interactiverun.md) allows, can have it, and
one which pickles what it types needs it.

## How to reproduce it

[`repro/`](repro/README.md) types two sources with a new driver:

```scala
object A
```

```scala
object B:
  def b(x: Boolean) = if x then () else ""
```

The second run fails the assertion. [`repro2/`](repro2/README.md) has a driver
whose compiler has `SpecializeInlineTraits`, and types a class which extends an
inline trait three times; the second run fails.

## The solution

Only the completers the typer makes hold a run, and only a definition of a
source has one. `cleanup` now replaces those and no others, in
`compiler/src/dotty/tools/dotc/interactive/InteractiveDriver.scala`:

```scala
private def isOfSource(completer: Type): Boolean = completer match
  case _: typer.Namer#Completer | _: typer.Namer#SuspendCompleter => true
  case _ => false
```

```scala
val sym = t.symbol
if (!sym.isCompleted && isOfSource(sym.infoOrCompleter)) sym.info = UnspecifiedErrorType
if (sym.isCompleted) sym.annotations.foreach { annot => ...
```

A symbol of the classpath, or a package, keeps the completer it has: a loader,
which holds no run, so nothing `cleanup` exists to release is kept by leaving
it. Nor is such a symbol completed here. `cleanup` goes on to look at each
symbol's annotations, which completes it; that is now done only for a symbol
which is completed already, so the driver does not load, after a run has ended
and its diagnostics are about to be returned, classes which the run itself did
not need.

The test is of the completer and not of the tree, since a tree with errors can
name a definition of its own source in a place which is not its definition.
