# Keep capture sets in the GADT approximation of a type

Keeps the capture set of a type member, such as the empty one of a frozen `Data`, when an inline method finds an instance by a pattern with a wildcard.

Always on: it only turns programs that upstream rejects into accepted ones.

## Context

A pattern match can teach the compiler something about a type — that an
abstract type is bounded, or what a wildcard stands for. Such knowledge (a
*GADT constraint*) holds only inside the case. Where an expression has its
expected type only because of it, Typer makes the fact permanent with a cast.
For a stable expression `x` the cast is to an intersection of three types:

```
x.type  &  approximation of x's widened type  &  expected type
```

The middle one is the *GADT approximation*: the type of `x` with whatever the
constraint knows filled in.

`summonFrom` in an inline method is such a match. Its patterns are types, and
a wildcard in one is constrained by the instance found:

```scala
transparent inline def find[label]: Any =
  scala.compiletime.summonFrom:
    case det: (Det { type Self = label } under (? <: Int)) =>
      box[det.Result](det.get)
```

## The problem

Until the capture checker runs, a capture set is an *annotation* on a type:
`Buf^{}` is `Buf @retains[...]`. The approximation was computed from each type
with its aliases resolved by `dealias`, which also drops annotations. So for an
instance

```scala
type Data = Buf^{}        // a buffer which can no longer be written to
given gif: (Det { type Self = String } under Int to Data)
```

the binding of `det` was cast to

```
gif.type & Det { type Self = String; type Limit = Int; type Result = Buf } & ...
```

with `Result = Buf`, the empty capture set gone. When capture checking sets the
cast's type up, `Buf`, a `caps.Mutable` class written without a set, is given
the one its class implies, `Buf^{any.rd}`. The binding then claims both
`type Result = Buf^{}`, from `gif.type`, and `type Result = Buf^{any.rd}`, and
`det.Result` is read as the second: what the method returns is no longer
frozen.

```
Found:    Buf^{any.rd}
Required: Buf^{}
```

In [Soundness](https://soundness.dev), `Media["image/gif"](gif)` is an inline
extractor which finds the detector for a media type this way, with a wildcard
for the certainty it establishes, `label is Detectable under (? <: floor)`.
A detector `... to Data` reads the content as frozen bytes, and every such
pattern failed.

## How to reproduce

Compile [`repro/detect.scala`](repro/detect.scala). See
[`repro/README.md`](repro/README.md).

## Solution

Under capture checking the approximation resolves aliases without dropping
annotations (`ApproximateGadtAccumulator` in
`compiler/src/dotty/tools/dotc/typer/Inferencing.scala`):

```scala
private def dealiased(tp: Type): Type =
  if config.Feature.ccEnabled then tp.dealiasKeepAnnots else tp.dealias

def apply(tp: Type): Type = dealiased(tp) match
  ...
```

An annotated type falls to the map's default case, which approximates the
type beneath the annotation and keeps the annotation. Without capture checking
nothing changes.

The approximation lost capture sets before upstream #27643 as well, but the
patch is carried from there on, where capture checking of inline expansions
made Soundness meet it.

The patch adds `tests/pos-custom-args/captures/gadt-cast-frozen.scala`.
