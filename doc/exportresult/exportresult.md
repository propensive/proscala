# Do not compare an export forwarder's body with its result type

Lets a method be exported when its result type has a capability in an invariant position, by taking it as given that the synthesized forwarder returns what it declares.

Always on: it only turns programs that upstream rejects into accepted ones.

## Context

An `export` clause synthesizes a *forwarder* for each exported method: a method
with the same signature, whose body calls the original with the forwarder's own
parameters. Its result type is the original's, and its body is a call of the
original, so the body has the declared type by construction.

Capture checking checks it anyway, as it checks every method body, and for one
kind of result type the check cannot succeed. A capability written in a method's
result type stands for a *fresh* capability: some capability, a different one at
each call. Where it is in a covariant position that is harmless, since the fresh
capability of a call can be returned as the fresh capability of the caller's own
result. In an invariant position the two must be the same, and they never are:

```scala
class Ref[T]
def make(): Ref[() => Unit] = new Ref
def again(): Ref[() => Unit] = make()   // error
```

```
Found:    Ref[() ->{any} Unit]
Required: Ref[() ->{any²} Unit]
Note that capability `any²` cannot flow into capture set {any}.
```

For `again` that is upstream's rule, and the patch leaves it alone. But a
forwarder is `again`, written by the compiler: an export of `make` fails with
the same message, reported on the `export` clause, and nothing the programmer
writes there can change it.

Until upstream #27643 an inline method's body was not capture checked, nor was
its forwarder's. Since then both are, which is where Soundness met it.

## Reproducing it

```scala
class Ref[T]

object lib:
  def make(): Ref[() => Unit] = new Ref
  inline def makeInline(): Ref[() => Unit] = new Ref

export lib.{make, makeInline}
```

Soundness's `contingency` has classes whose type parameter is a type constructor
that says how a block is to be typed — here, as a context function taking a
`Tactic`, which is a capability:

```scala
inline def deferRecover[errors <: Hazard](inline handler: PartialFunction[Exception, Any])
:   Recovery[[result] =>> Tactic[errors] ?=> result] =

  Recovery(handler)
```

and the umbrella package exports it: `export contingency.deferRecover`. The type
lambda is an invariant argument, and both the `Tactic` and the function's own
capture set are capabilities in it.

## Solution

In `Recheck.recheckDefDef`, a forwarder's body is rechecked without an expected
type:

```scala
if tree.rhs.isEmpty || sym.is(Macro) then resType
else if sym.is(Exported) then
  recheck(tree.rhs)
  resType
else recheck(tree.rhs, resType)
```

The body is still rechecked — the call it makes is checked as any call is, its
arguments against the original's parameters — and only the comparison of its
type with the declared result is left out. That comparison has nothing to find:
the two types are one type, written once, in the method which is exported.
A method which calls `make` and returns the result as its own, written by hand,
is rejected as before.

The patch adds `tests/pos-custom-args/captures/export-invariant-result.scala`.

## Related

[`exportuses`](../exportuses/exportuses.md) leaves out another check which a
forwarder cannot pass and need not: the escaping uses of its type parameters'
bounds.

## Upstream

The forwarder of an ordinary method is rejected by upstream before #27643 too;
the patch is `needed-from` #27643 (ee3246d667), where exports of inline methods
began to fail and the need arose. Not reported upstream at the time of writing.
