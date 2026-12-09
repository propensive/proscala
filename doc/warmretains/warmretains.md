# Keep a capture set through a type map in a run without capture checking

Keeps the capture sets written in a library method's signature when the method is first used by a run without capture checking, so that a later capture-checked run of the same compiler does not take it to be pure.

## Context

A capture set written in a type, `Box^{tactic}`, is held as an annotation on
it: `Box @retains[tactic.type]`. Types are rewritten all the time by **type
maps** — to substitute a method's parameters, to see a member from a prefix, to
avoid a private name — and a map over an annotated type maps the annotation
too, since the capture set refers to things the map may change.

For capture sets this is work a compilation without capture checking has no
need of, so `RetainingAnnotation.mapWith` did not do it there:

```scala
override def mapWith(tm: TypeMap)(using Context): Annotation =
  if Feature.ccEnabledSomewhere then mapWithCtd(tm) else EmptyAnnotation
```

`EmptyAnnotation` makes the mapped type lose the annotation altogether.
`Feature.ccEnabledSomewhere` is true if any unit of the current run enabled
capture checking.

That is sound for types a run makes and throws away. But the type of a method
read from TASTy is made by type maps too — `TreeUnpickler` builds a method type
from its parameter symbols with `MethodType.fromSymbols`, which substitutes
them, and passes every public member's type through
`Checking.checkNoPrivateLeaks` — and it is made **once**, by whichever run
first uses the method. A compiler which compiles several runs (a REPL, a build
server, a tool compiling a corpus) keeps it for all the later ones.

So where the first run to use a capture-checked library's method has no capture
checking, the method's type loses every capture set written in its signature,
for good. Its owner is still marked as capture checked, so a later run which
does check captures takes the type as one that was written without capture
sets: as pure.

Upstream's compiler does the same.

## How to reproduce

[`repro/`](repro/) has a library, compiled with capture checking:

```scala
trait Tactic extends caps.SharedCapability

class Box(val run: () => Int)

def keep(tactic: Tactic): Box^{tactic} = Box(() => 1)
```

and a driver which compiles two sources in one compiler, each in a run of its
own. The first, without capture checking, only refers to the method:

```scala
object Earlier:
  def f = lib.keep
```

The second has capture checking, and forgets what `keep`'s result captures:

```scala
import language.experimental.captureChecking
object Checked:
  def leak(tactic: lib.Tactic): lib.Box = lib.keep(tactic)
```

A new compiler rejects it, with `Found: lib.Box^{tactic}`, `Required: lib.Box`.
After `Earlier`, the result of `keep` is a plain `lib.Box`: with
[warmsetup](../warmsetup/warmsetup.md) alone `Checked` compiles, and without it
the only complaint is about the argument, `Found: (tactic : lib.Tactic)`.

In Soundness, a method which returns something capturing its `Tactic` — a
closure or an iterator which may still raise — has such a signature, and a
document which Fuel compiled without capture checking was enough to make every
later use of it unchecked.

## Solution

The annotation is mapped whatever the run checks:

```scala
override def mapWith(tm: TypeMap)(using Context): Annotation =
  mapWithCtd(tm)
```

A type's capture sets are then part of it in every run, as they already were
wherever no map had touched them: a type alias, a class's parents and a `val`
read from TASTy kept theirs. Code which is not capture checked ignores them, as
it ignores those.

The cost is the mapping itself, in runs without capture checking, of the
annotations which capture-checked libraries bring: none for code which uses no
such library.

The fix is always on.
