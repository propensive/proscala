# Leave packages as they are when an interactive driver cleans up after a run

Stops `InteractiveDriver` replacing the info of a package's symbol with an error after a run, which left the empty package without its class for as long as the driver lived.

Always on: it turns a failed assertion into a run.

## Context

An `InteractiveDriver` keeps one compiler, and the tree of each file it has
typed, from run to run. A symbol in a kept tree which was never completed still
has its *completer*, and a completer of a definition in a source holds the
context it was made in, and through that the whole run. So after each run the
driver walks the tree and puts an error in place of every such completer:

```scala
private def cleanup(tree: tpd.Tree)(using Context): Unit = {
  ...
      tree.foreachSubTree { t =>
        if (t.symbol.exists && t.hasType) {
          if (!t.symbol.isCompleted) t.symbol.info = UnspecifiedErrorType
```

That is right for a definition of the source, which the next run types anew.
It is applied to every subtree with a symbol, though, a reference as much as a
definition, and so to symbols which belong to no source.

Since upstream #27612, `SpecializeInlineTraits` leaves such a reference. For a
unit with a specialization of an inline trait it makes the unit's tree again,
with the source's own packages inside a clause for the empty package:

```scala
cpy.PackageDef(pkg)(Ident(defn.EmptyPackageVal.namedType), ...)
```

`defn.EmptyPackageVal` is one of the definitions of the driver's context, made
once and shared by every run. In a driver which has typed nothing in the empty
package, nothing has completed it. `cleanup` meets the `Ident`, finds the
symbol not completed, and gives it the error. From then on the empty package
has no module class, in that run and every later one.

The next run fails where that class is wanted: `MegaPhase.transformTree`, for
a package clause, makes a context owned by the package's module class, and
`setOwner` asserts that there is one.

```
java.lang.AssertionError: assertion failed
  dotty.tools.dotc.core.Contexts$FreshContext.setOwner(Contexts.scala:702)
  dotty.tools.dotc.transform.MegaPhase.transformUnnamed$1(MegaPhase.scala:235)
```

The stock `InteractiveCompiler` stops before `SpecializeInlineTraits`, so
upstream's own driver does not meet this. A driver which supplies its own
compiler, as [interactiverun](../interactiverun/interactiverun.md) allows, can
have the phase, and a language server which pickles what it types needs it:
without it, a class which extends an inline trait is pickled without the
members a whole compile copies into it. Soundness has such classes;
`stratiform`'s `Tel.Parser` extends zephyrine's inline trait `Cursor.Snapshot`.

## How to reproduce it

[`repro/`](repro/README.md) has an inline trait, compiled first:

```scala
package lib

inline trait Snapshot[operand]:
  protected var held: Int = 0
  def adopt(value: operand): Unit = held += 1
```

a source which the driver types three times:

```scala
package use

final class Parser extends lib.Snapshot[Byte]
```

and the driver, whose compiler has the phase and a miniphase after it:

```scala
final class Kept(settings: List[String])
extends InteractiveDriver(settings, CachedLogicalPackage.none):
  override protected def newCompiler(using Context): Compiler = new InteractiveCompiler:
    override def phases: List[List[Phase]] =
      List(List(new parsing.Parser), List(new typer.TyperPhase), List(new transform.PostTyper),
        List(new transform.SetRootTree), List(new transform.CheckInlineTraits),
        List(new transform.SpecializeInlineTraits), List(new transform.CookComments))
```

Without the patch the first run finishes and spoils the symbol, and the second
fails the assertion. A plain `Compiler` given a new `Run` each time is not
affected: only the driver cleans up.

## The solution

`cleanup` passes over a package's symbol, in
`compiler/src/dotty/tools/dotc/interactive/InteractiveDriver.scala`:

```scala
if (t.symbol.exists && t.hasType && !t.symbol.is(Flags.Package)) {
  if (!t.symbol.isCompleted) t.symbol.info = UnspecifiedErrorType
```

A package is never a definition of the source being typed. Its completer comes
from the definitions of the context or from the classpath, and holds no run,
so nothing `cleanup` exists to release is kept by leaving it. `Package` is a
flag a symbol has from the start, so the test completes nothing; and the
symbol is passed over whole, since looking at its annotations, as `cleanup`
goes on to do, would complete it.

The change is in `cleanup` and not in the phase because it holds for any phase
a driver's compiler may have which names a package nobody has completed.

The patch is carried only where upstream has #27612: before it,
`SpecializeInlineTraits` made no such reference, and nothing is known to
reach the fault.
