# Have a version of a source which has been typed again let go of what it holds

Stops a kept `InteractiveDriver` holding every version it has typed of two sources which refer to each other.

Always on: it changes what a driver holds, and nothing it answers.

## Context

An `InteractiveDriver` keeps one compiler from run to run, and types a file
again each time it is edited. The new run makes new symbols for the file's
definitions, and those of the version before are *stale*: no longer entered
where they were, but still named by whatever was typed against them, which
includes the kept tree of every other file that refers to the first.

[stalechain](../stalechain/stalechain.md) dealt with one way a stale symbol
held more than itself: it kept the denotation of the symbol which replaced it.
Since then a stale symbol holds only its own. But its own is enough, when two
sources refer to each other:

```scala
object A:
  class Item:
    def other(item: B.Item): Int = 1
```

```scala
object B:
  class Item:
    def other(item: A.Item): Int = 1
```

A class symbol holds two things which name other symbols. One is the info of
its denotation: its members, and their signatures. The other is the tree it
retains, since the driver sets `-Yretain-trees`. Both name the symbols of other
sources *as they were when the class was typed*:

```
B.Item, as it is now
  its info -> `other` -> its parameter's type -> A.Item, the version B was last typed against
  the tree it retains -> the parameter of `other` -> B.Item, the version that A was typed against
  the tree it retains -> A.Item, the version before -> …
```

So when `A` and `B` are typed in turn, each version of one is held by the
version of the other which was typed next, back to the first run. An editor
with two documents of one module open is in exactly this state. For two sources
of 300 short methods each the driver held 3.2 MB more every run; Soundness's
`exegesis.Lsp.scala` and `exegesis.LspSession.scala`, typed in turn, went from
154 MB to 454 MB in 80 runs.

## How to reproduce it

[`repro/`](repro/README.md) types those two sources in turn, sixty runs, and
says what is held after a full collection:

```
of the 4th run, the symbol of A.Item was still held
held after 30 runs: 131 MB; after 60 runs: 227 MB
```

## The solution

When a file has been typed again, the driver has every definition of the
version before let go of what it holds, in
`compiler/src/dotty/tools/dotc/interactive/InteractiveDriver.scala`:

```scala
for (top, defined) <- definitions if !entered(top) do
  for sym <- defined do
    val denot = sym.lastKnownDenotation
    if denot.symbol eq sym then
      denot.info = UnspecifiedErrorType
      denot.annotations = Nil
    sym.defTree = tpd.EmptyTree
    sym match
      case cls: ClassSymbol => cls.rootTreeOrProvider = tpd.EmptyTree
      case _ =>
```

The symbol itself stays, for whatever still names it. What it answers does not
change: a stale symbol which is asked for its denotation looks up the symbol
which stands in its place, and answers with that symbol's. Its own info is read
only if nothing replaced it, because the definition is gone from the source,
and for that an error is the right answer.

Three details:

- **A definition which was not replaced is left whole.** A definition at the
  top level which is still entered in its package, as one is when the file has
  moved to another package, is still valid, with everything in it.
- **The driver notes what a tree defines when it types it.** After a run it
  records, for each definition at the top level, the symbols defined within.
  Finding them later, in the old tree, would ask each tree for its symbol in
  the new run; that recomputes types which the new trees share, brings stale
  symbols forward, and holds the very versions which were to be let go.
- **`close` lets go of the note**, as it does of the file's tree.

With the patch the reproduction holds 42 MB after thirty runs and after sixty,
and the fourth run's symbols are collected.
