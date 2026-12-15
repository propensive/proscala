# aliasrun

Stops capture checking from failing with "denotation … invalid in run" when a file which was suspended for a macro uses an opaque type from a library.

## Context

A **run** is one pass of the compiler over a set of files. A file which calls
a macro defined in another file of the same compilation cannot be compiled
until the macro has been: the compiler **suspends** it, finishes the others,
and compiles it in a second run. What the first run learnt about the classes
on the classpath is kept, and each piece of it is brought forward to the
second run as it is used; a piece which is used in a context of the wrong run
is a fault, which the compiler checks for and stops at.

Capture checking rewrites the types a compilation uses with a **type map**,
`Setup`'s `toCapturing`. A type map carries a context, `mapCtx`, and does not
map everything at once: where a type holds a **lazy reference** — as the info
of a package does for the alias of each opaque type in it — the map leaves a
lazy reference of its own, which maps the alias when it is first asked for.
That may be in a later run than the one the map was made in, and
`TypeMap.mapOver` allows for it, by giving the map the later run's context
for as long as the mapping takes:

```scala
case tp: LazyRef =>
  LazyRef { refCtx =>
    given Context = refCtx
    val ref1 = tp.ref
    if refCtx.runId == mapCtx.runId then this(ref1)
    else // splice in new run into map context
      val saved = mapCtx
      mapCtx = mapCtx.fresh.setPeriod(Period(refCtx.runId, mapCtx.phaseId)).setRun(refCtx.run)
      try this(ref1) finally mapCtx = saved
  }
```

`toCapturing` is also a `FollowAliasesMap`, which maps a type by first
following its aliases. That trait took a context of its own when the map was
made, and looked the alias up in it, not in `mapCtx`:

```scala
trait FollowAliasesMap(using Context) extends TypeMap:
  def mapFollowingAliases(t: Type): Type = t match
    case t: LazyRef => mapOver(t)
    case _ =>
      val t1 = t.dealiasKeepAnnotsAndOpaques   // the context of the first run
```

So a type mapped in the second run had its alias looked up in the first.
Until upstream #27730 that did not show here: `toCapturing` mapped a type's
parts before it followed its aliases. #27730 removed that first mapping, which
was done twice over and cost exponential time, and from that commit on the
reproduction below stops the compiler.

## How to reproduce it

A library with two opaque types in one package, one of whose aliases names an
opaque type of another package:

```scala
package lib

object Unset

opaque type Optional[value] = value | Unset.type | base.Text
opaque type Other = Int

def keep[value](value: Optional[value]): Optional[value] = value
def other(value: Other): Other = value
```

and two files compiled together against it, under capture checking. The first
defines a macro and uses `Other`, so that the first run maps the info of
`lib`'s package and leaves `Optional`'s alias lazy:

```scala
object Macro:
  transparent inline def one(): Int = ${impl}
  def impl(using Quotes): Expr[Int] = '{1}

  def first(count: lib.Other): lib.Other = lib.other(count)
```

The second calls the macro, so is compiled in the second run, and is the
first to need `Optional`'s alias:

```scala
object Use:
  val one: Int = Macro.one()
  case class Counted(name: String, count: lib.Optional[Int])
  def second(count: lib.Optional[Int]): lib.Optional[Int] = lib.keep(count)
```

The compiler stops:

```
java.lang.AssertionError: assertion failed: denotation module class base$package$ invalid in run 2. ValidFor: Period(3.1-14)
```

It was found in [Soundness](https://soundness.dev), whose `Optional` is such
a type: a test suite with a case class holding an `Optional[Int]`, in a file
suspended for a macro, stopped the compiler on Proscala 1.6.2's build of
upstream `main`.

## The solution

`FollowAliasesMap` looks the alias up in the map's context, which is the
right run whenever the map is at work:

```scala
case _ =>
  // In the map's context, not the one the map was made in: a lazy reference
  // which is forced in a later run is mapped in that run (see `mapOver`).
  val t1 = t.dealiasKeepAnnotsAndOpaques(using mapCtx)
```

Within one run `mapCtx` is the context the map was made in, so nothing else
changes. The fix is always on. The patch is carried from the 3.10 stream's
upstream commit, which is just before #27730: there the code is the same and
the crash does not show, and the test the patch adds is run all the same.

## From upstream #27643

Upstream #27643 (`ee3246d667`, on `main` in December 2026) moved capture
checking to straight after `PostTyper`, before the inliner: a call of an
ordinary `inline` method is checked against the method's signature, and its
expansion is never checked. What this patch is about then arises only for
a `transparent inline` macro, which Typer expands before capture checking. The patch is kept
for that case, and the reproduction is written with `transparent inline`, which
shows the problem on every upstream the patch applies to.
