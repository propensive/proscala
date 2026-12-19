# Take the type tree of a sequence argument for inferred under capture checking

Lets a sequence be passed as `xs*` to a repeated parameter of frozen elements when the element type of `xs` was inferred.

Always on: it only turns programs that upstream rejects into accepted ones.

## Context

Under capture checking, a class which extends a capability trait is written
with an implied capture set. `Buf`, a `caps.Mutable` class, means `Buf^{any.rd}`
wherever it is *written* without a set; a buffer which may no longer be written
to is `Buf^{}`, said explicitly:

```scala
class Buf extends caps.Mutable
type Data = Buf^{}
```

The rule is for types a programmer wrote. A type the compiler *inferred* is
treated differently: capture checking's `Setup` gives every capability class in
it a capture set variable, which is then solved from what flows into it. The
compiler tells the two apart by the kind of tree: an `InferredTypeTree` for the
type of `val s = ...`, a plain `TypeTree` or a written tree otherwise.

A sequence argument, `join(xs*)`, is a typed expression `xs: T*`, and Typer
makes its type tree itself, from the type of `xs` — as a plain `TypeTree`.
Until upstream #27643 that did not matter: capture checking ran after
`ElimRepeated`, which had already turned the argument into an ordinary one.
Since #27643 capture checking runs straight after PostTyper, sees the tree, and
takes it for a type which was written.

## The problem

Usually the type of `xs` says all there is to say, capture sets included, and
reading it as written changes nothing. But type inference does not always keep
an empty capture set. Here the element type is found through a bound:

```scala
def view[element, list <: List[element]](list: list): Seq[element] = list
def join(parts: Data*): Int = parts.length

val frames: List[Data] = ...
val parts = view(frames)
join(parts*)
```

Typer instantiates `element` to `Buf`, with no capture set. For the `val`
that is harmless, since its type is inferred: `Setup` makes it `Seq[Buf^?]`,
and the variable is solved to the empty set that `frames` has. The type tree of
`parts*` holds the same bare `Buf`, but is taken for written, so it becomes
`Buf^{any.rd}*`, and the argument is rejected:

```
Found:    (Buf^{any.rd})*
Required: (Buf^{})*
```

In [Soundness](https://soundness.dev), `Data` is a frozen array of bytes,
`Array[Byte]^{}`, and its `List` is spread into a repeated parameter through an
instance whose element type is inferred exactly like this, so every
`join(frames*)` of a list of `Data` failed.

## How to reproduce

Compile [`repro/spread.scala`](repro/spread.scala) with an upstream compiler
from #27643 on. See [`repro/README.md`](repro/README.md).

## Solution

`Setup` sets the type tree of a sequence argument up as the inferred type it is
(`compiler/src/dotty/tools/dotc/cc/Setup.scala`):

```scala
case tree @ Typed(expr, tpt) if tpt.tpe.isRepeatedParam =>
  cpy.Typed(tree)(transform(expr), transformTT(tpt, inferred = true))
```

A repeated type cannot be written in an ascription, so every such tree is one
Typer made. Its capability classes get capture set variables, and rechecking
the expression against it puts into them what the elements of `xs` capture.
Nothing is lost by that: a sequence whose elements are not frozen still fails
against `Buf^{}*`, now because its elements' capture set cannot flow into the
empty one.

The patch adds `tests/pos-custom-args/captures/seq-arg-inferred.scala` and
`tests/neg-custom-args/captures/seq-arg-inferred.scala`.
