# Put back what a run of an interactive driver which did not finish replaced in its packages

Stops a run of an `InteractiveDriver` which was cancelled, or ended by an exception, leaving its source's definitions entered and untyped, so that other sources were given errors they do not have.

Always on: a driver whose runs all finish does what it did.

## Context

A language server types a file a moment after an edit, and abandons that run
when the next edit arrives: [interactiverun](../interactiverun/interactiverun.md)
lets it, with `cancel`, and says of a run which did not finish that nothing of
it is kept. That was true of what the driver itself holds, the file's source
and trees. It was not true of the packages.

The typer works on a source in two steps. It first *enters* the source's
definitions in their packages: new symbols, each with a completer, in place of
those the run before made. Only then does it type them. A run stopped between
the two, or part of the way through the second, left the package holding
symbols which nothing had typed.

A later run cannot type them either. A completer belongs to the run which made
it, and when it is asked in another, the compiler gives up:

```scala
if ctx.runId > creationContext.runId then // if the context wasn't rebased above
  denot.info = UnspecifiedErrorType
```

So until the stopped source was typed again to its end, any *other* source
which named one of its definitions was told so:

```
3. A, stopped:    Cancelled
4. B again:       finished; errors: [line 3: unspecified error]
```

The error is false, and it is reported in a file nobody was editing. What the
typer had reached before it was stopped was sound, and what it had not was the
error, so whether a server saw it depended on how far a run had got.

The driver's context was wrong too. After a stopped run it was the context of
the run before. But the stopped run had brought forward whatever it asked for,
and a context of an earlier run can no longer ask for those:
`denotation object A invalid in run 4. ValidFor: Period(5.1-5)`.

## How to reproduce it

[`repro/`](repro/README.md) has two sources, `B` naming a member of `A`:

```scala
package p
object A:
  def a: Int = 1
```

```scala
package p
object B:
  def b: Int = A.a
```

and a driver whose typer stops a run of `A` after its definitions are entered,
by `cancel` or by throwing. `B` is then typed again.

## The solution

A run keeps note of what it does to packages, where a driver asks it to, in
`compiler/src/dotty/tools/dotc/Run.scala`:

```scala
private[dotc] var packageChanges: mutable.ArrayBuffer[(Symbol, Symbol, Symbol, Types.Type)] | Null = null
```

`PackageClassDenotation` writes to it at the two places a package's members
change: where a symbol is entered, perhaps in place of another of its name, and
where the classes of an earlier version of a file are unlinked. Each note is
the package, the symbol taken out, the symbol entered, and the completer the
entered symbol had.

When a run does not finish, whatever ended it, `InteractiveDriver` undoes the
notes, last first:

```scala
for (pkg, removed, entered, completer) <- changes.reverseIterator do
  val ofSource = completer match
    case _: typer.Namer#Completer | _: typer.Namer#SuspendCompleter => true
    case _ => false
  if !entered.exists || ofSource then
    val denot = pkg.denot.asClass
    if entered.exists then denot.delete(entered)
    if removed.exists then
      val scope = denot.unforcedDecls.openForMutations
      val name = removed.lastKnownDenotation.name
      if !scope.lookupAll(name).contains(removed) then scope.enter(name, removed)
```

Only what the typer entered is taken out: a class the run loaded from the
classpath stays. The packages then hold the source as its last finished run
left it, which is what the driver's trees of it are, and another source is
typed against that.

The current context becomes that of a new run in which nothing is compiled, in
which everything can be asked for. A stopped run therefore takes two of the
runs a compiler has ([runsleft](../runsleft/runsleft.md)).

A run which is stopped by an exception the driver does not catch, which it
passes on, is undone in the same way.
