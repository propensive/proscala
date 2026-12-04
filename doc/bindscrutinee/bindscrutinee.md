# Give a variable bound through a TypeTest the scrutinee's type too

Types a pattern variable whose pattern is checked by a given `TypeTest[S, T]` as `S & T`, not as `T` alone, so that what was known of the scrutinee is kept.

## Context

A type pattern `case x: T` whose test cannot be made on the erased class looks
for a given `scala.reflect.TypeTest[S, T]`, where `S` is the scrutinee's type.
The same happens for an extractor pattern `case x @ Extractor(..)` whose
`unapply` takes a `T` the scrutinee is not known to be. The typer rewrites
`x @ (e: T)` first to `x @ tt(e)` and then to `tt(x @ e)`, so that the variable
is bound to what the test returns.

`TypeTest.unapply` is declared

```scala
def unapply(x: S): Option[x.type & T]
```

so what it returns is the scrutinee itself, at a type which keeps everything
known of it. But the rewrite types the inner binding with `T` as its expected
type, and the variable gets `T` alone.

That is harmless when `T` is a subtype of `S`, as it is for a class hierarchy.
It loses information when `S` and `T` describe independent aspects of the same
value. Soundness's macro API represents a term by one opaque type, `Term`, and
refines it in two directions: `Term of Int` is a term whose static type is
`Int`, and `Term in Apply` is one whose syntactic shape is an application.
Matching a `Term of Int` against the shape `Apply` should yield a
`Term of Int in Apply`; upstream yields a `Term in Apply`, and the macro has
forgotten what type its term has.

## Reproduction

[repro/repro.scala](repro/repro.scala) has a trait with a type member, an
opaque subtype of it, and a `TypeTest` for that subtype from any scrutinee:

```scala
trait Box { type Content }

object Boxes:
  opaque type Open <: Box = Box

  given test: [S <: Box] => TypeTest[S, Open]:
    def unapply(box: S): Option[box.type & Open] = Some(box.asInstanceOf[box.type & Open])

import Boxes.*

def open(box: Box { type Content = Int }): Box { type Content = Int } & Open = box match
  case open: Open => open
```

Upstream rejects the last line: `open` is an `Open`, and its `Content` is no
longer known to be `Int`.

```
Found:    (open : Boxes.Open)
Required: Box{type Content = Int} & Boxes.Open
```

## Solution

Under `-Zscrutinee-binders`, the expected type of the inner binding is the
intersection of the scrutinee's type and the tested type, where the tested
type is not already a subtype of the scrutinee's:

```scala
val bindPt =
  if config.Proscala.enabled(config.Proscala.ScrutineeBinders)
    && fn.symbol.owner.derivesFrom(defn.TypeTestClass)
    && !(arg.tpe <:< pt)
  then pt & arg.tpe
  else arg.tpe
```

`typedBind` already gives a variable the intersection of its pattern's type and
its expected type when neither subsumes the other, so nothing else changes.

The patch applies only where the test is a `TypeTest`. A `ClassTag` can also
serve as a type test, but its `unapply` returns an `Option[T]` and promises
nothing about the scrutinee, so its binding is left as upstream types it.

It is gated because it changes the type inferred for a variable in code which
compiles today: the new type is a subtype of the old one, but a more precise
type can change which overload or given is chosen further on.
