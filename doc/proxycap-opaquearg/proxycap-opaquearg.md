# Check a closure argument of an inline call inside the cast to its opaque proxies

Closes a hole in capture checking through which a block passed to an inline method could let its exclusive parameter escape, when the method belongs to an object with an opaque type beside it.

Always on: it makes [proxycap](../proxycap/proxycap.md) keep its guarantee, that a closure passed to an inline method is checked as its parameter declares. The programs it newly rejects are those the same call rejects where the method is not inline.

## Context

A method which lends a mutable value to a block declares the block's parameter
exclusive:

```scala
def build(lambda: Builder^ => Unit): Table
```

The `^` on the parameter is a capability which belongs to the block alone.
Capture checking makes it *local* to the closure passed, so a closure which
stores its `Builder` somewhere that outlives it is rejected: `build` can hand
back its table as immutable, knowing that nothing still holds the builder.

When an inline method is expanded, each argument is bound to a *proxy*, a local
`val`, and [proxycap](../proxycap/proxycap.md) chooses the type the proxy is
checked at: for a closure, its parameters and result as declared, so that this
check is still made.

There is one more step for a method of an object which can see through an
opaque type. Inside `object Table`, beside `opaque type Table = Vector[Int]`,
the two are the same type; where the method is expanded they are not. So the
inliner makes an *opaque proxy*, a reference to the enclosing object at a type
which exposes the alias, and casts each argument whose type mentions the
object to that type as seen through the proxy:

```scala
val lambda$proxy1: ((table: Table.Builder^) -> Unit) & ((table: $proxy1.Table.Builder^) -> Unit) =
  { (table: Table.Builder^) => ... }.asInstanceOf[...the same...]
```

## The problem

```scala
opaque type Table = Vector[Int]

object Table:
  class Builder extends Mutable:
    update def put(key: Int): Unit = ...
  def build(lambda: Builder^ => Unit): Table = ...
  transparent inline def viaInline(lambda: Builder^ => Unit): Table = build(lambda)
```

```scala
var later: () => Unit = () => ()
Table.viaInline { table => later = () => table.put(1) }
later()   // writes to a builder whose table was handed back as immutable
```

This was accepted. The same call of `build`, or of an identical inline wrapper
defined outside `Table`, is rejected:

```
Local any created in method $anonfun of parameter parameter table of method $anonfun
leaks into capture scope of an enclosing function.
```

Capture checking rechecks the operand of a cast with no expected type. The
closure, now the operand of the inliner's cast, was therefore checked as a
closure whose parameter declares nothing: its capture set became a variable
like any other, nothing made a capability local to the closure, and nothing
stopped the parameter leaving. The proxy's own type did keep the parameter
declared, but the closure was never compared with it, since the cast stands
between the two. Upstream has the same hole, from 3.10.0 on.

## The solution

In `Inliner.paramBindingDef`, a closure found inside such a cast is ascribed,
inside the cast, the type a closure's proxy is checked at:

```scala
val checkedArg = arg match
  case cast @ TypeApply(fn @ Select(closure @ closureDef(_), _), targs)
  if Feature.ccEnabled && fn.symbol == defn.Any_typeCast && !isByName =>
    val closureType = closure.tpe.widen
    val checkedType = proxyType(closureType, closure)
    ...
    val ascribed = Typed(closure, TypeTree(closureType)).withSpan(closure.span)
    if (checkedType ne closureType) || checkedInferred then
      ascribed.putAttachment(ProxyCaptures, (checkedType, checkedInferred))
    cpy.TypeApply(cast)(cpy.Select(fn)(ascribed, fn.name), targs)
  case _ => arg
```

The ascription's own type tree is the closure's type as Typer has it, so
nothing changes for the phases before capture checking; the type to check at
travels in the `ProxyCaptures` attachment, as it does for a proxy. `cc.Setup`
reads it for a `Typed` node as it does for a proxy's `ValDef`, and
`TreeTypeMap` maps it where an expansion is itself expanded. Capture checking
then checks the closure against a type whose parameter is declared, and the
escape is reported exactly as it is for the call which is not inlined. Outside
capture checking the tree is as it was.

## Relevance to Soundness

Proscenium's `Map.build` lends its block a `Map.Builder[key, value]^`, and
`Map` is an opaque type with `Builder` in its companion. When `build` was
briefly made `inline`, to choose a table from its type arguments, a test that
a builder cannot outlive its block began to fail: the block was being checked
as described above. `build` had to be made an ordinary method again, with the
choice left to a typeclass found at the call.

## From upstream #27643

Upstream #27643 (`ee3246d667`, on `main` in December 2026) moved capture
checking to straight after `PostTyper`, before the inliner: a call of an
ordinary `inline` method is checked against the method's signature, and its
expansion is never checked. What this patch is about then arises only for
a closure passed to a `transparent inline` method, which Typer expands before capture checking. The patch is kept
for that case, and the reproduction is written with `transparent inline`, which
shows the problem on every upstream the patch applies to.
