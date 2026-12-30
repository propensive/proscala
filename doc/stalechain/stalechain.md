# Do not let a stale symbol keep the denotation of the symbol which replaced it

Stops a compiler which is kept between runs from holding every version of a source it has typed: a kept `InteractiveDriver` grew by about 1.5 KB for each line of a file, each time the file was typed, and now stays level.

Always on: it changes what the compiler keeps, and nothing it produces.

## Context

A language server keeps an `InteractiveDriver` for as long as a project is open,
and types a file again at each pause in its editing. Each run makes new symbols
for what the file defines, and puts them in their package in place of the old.

The old symbols do not vanish. Anything typed against the earlier version still
refers to them: the tree of another open file, or the signature of a definition
in another source. Such a symbol is *stale*. In interactive mode the compiler
accepts it, and when it is asked for its denotation it is *brought forward*:
`SingleDenotation.bringForward` looks in the symbol's owner for the symbol of
the same name which is there now, and answers with that symbol's denotation.

```scala
if acceptStale(symd) && ... then
  return symd.currentSymbol.denot.orElse(symd).updateValidity()
```

A symbol remembers the last denotation it gave, in `lastDenot`, so as not to
work it out again in the same period.

## The problem

`Symbol.recomputeDenot` stored what `bringForward` answered:

```scala
val newd = lastd.current.asInstanceOf[SymDenotation]
if newd.exists || ... then
  lastDenot = newd
```

For a stale symbol that is the denotation of *another* symbol, the one which
replaced it. A denotation holds its symbol, so the old symbol now holds the new
one: its class, the class's members, and, as the driver sets `-Yretain-trees`,
their trees.

That alone would hold one version too many. But the new symbol is replaced in
its turn by the next run, and when *it* is asked for its denotation it holds the
one after. And it is asked, in every run. Take an object with a nested class,
which another source names:

```scala
object Subject:                       // the file being edited
  class Item: ...

class Helper(val item: Subject.Item)  // another source
```

The type `Subject.Item` in `Helper`'s signature outlives a run, with the `Item`
of the last version. In the next run the compiler checks whether that symbol is
still valid, which asks its owner, the `Subject` of the last version, for its
denotation. So each version's object comes to hold the next:

```
Subject (run 3) → denotation of Subject (run 4) → Subject (run 4)
                → denotation of Subject (run 5) → Subject (run 5) → …
```

Whatever holds one early symbol holds every version typed since. In a trial on
a file of 3,006 lines from Soundness, a driver held 4.5 MB more after each run:
174 MB after two runs, 440 MB after sixty, and so on until it was let go.
Closing the file returned nothing.

## How to reproduce it

[`repro/`](repro/README.md) types such a file thirty times, and says what the
driver holds after the tenth run and after the last, and whether a class symbol
of the third run could be collected.

## The solution

A denotation which belongs to another symbol is not stored:

```scala
val newd = lastd.current.asInstanceOf[SymDenotation]
if newd.exists && (newd.symbol ne this) then
  checkedPeriod = Nowhere
else if newd.exists || ... then
  lastDenot = newd
```

The stale symbol keeps its own last denotation, and answers as before: `newd` is
still what `denot` returns. `checkedPeriod` is cleared so that the next request
looks again, which is a lookup of a name in the owner's scope. Nothing holds
anything newer than itself, so an old version is held only for as long as
something refers to it directly, and there is no chain.

With the change the same driver holds 169 MB after two runs and 170 MB after a
hundred and fifty, and a run takes as long as it did (about 0.6 s).

Only a symbol which has been replaced by another is affected, and that happens
only where stale symbols are accepted: in interactive mode, and under
`-Ytest-pickler`. What such a symbol answers was compared before and after, for
the 4,447 symbols of one version of that file after nine more runs: denotation,
name and type are the same for each. One answer differs:
`isDefinedInCurrentRun` was true of a replaced symbol once it had been asked for
its denotation, since it read the run of whatever `lastDenot` held, and is now
false, as `isValidInCurrentRun` was all along. The presentation compiler's 2,055
tests give the same results with the change as without.

## Relevance to Soundness

Fever, the language server for Soundness, keeps a driver for each workspace.
Because of this growth it reckons what each run leaves behind and replaces the
driver at about 256 MB, which a large file reaches in sixty runs or so. In the
trials above what a driver holds no longer depends on how many runs it has made.
