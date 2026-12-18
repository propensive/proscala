# Relate a closure's parameter types to those expected before its body

Gives the capture set variables of a closure's inferred parameter types their upper limit before the closure's body is checked, where the expected types have variables of their own.

Always on: it only turns programs that upstream rejects into accepted ones.

## Context

A closure `x => body` passed where a function is expected has no parameter types
written: they are inferred, and capture checking gives each a capture set
variable wherever something might be captured. Before it checks the body,
`recheckClosureBlock` copies in what the expected function type says — but only
the capture sets there which are already *constant* (`adoptCaptures`). The rest
is found out at the end, when the finished closure is compared with its expected
type.

That is too late for a variable in a contravariant position. A `val` in the body
has an inferred type too, and when its definition ends its variables are solved:
those in covariant positions stay as small as they are, and those in
contravariant positions — the parameter of a function type inside the value's
type — are widened to their *largest* permitted value. If the value came out of
the closure's parameter, "permitted" is whatever the parameter's own variable
allows, and with nothing yet said about that, the answer is the universal set.
It is written into the parameter's variable as well, since the two are linked;
and the closure then fails to conform to its expected type, which never allowed
it.

The expected type has variables rather than constants when it comes from
something inferred: here, a type member of a typeclass instance whose type
arguments the compiler worked out.

## Reproducing it

```scala
trait Mappable[Self]:
  type Operand
  def map[E2](self: Self)(f: Operand => E2): List[E2]

extension [S](self: S)(using m: Mappable[S])
  def each[E2](f: m.Operand => E2): List[E2] = m.map(self)(f)

class Spec[origin]:
  type Reading = Box[(origin, Cap) -> Any]

  def a(readings: List[(String, Reading)]): List[String] =
    readings.each: (kind, reading) =>
      kind
```

([`repro/closure.scala`](repro/closure.scala) has the `given` which makes
`Mappable[List[E]]`'s `Operand` an `E`.) The closure takes a pair apart, which
binds `reading` to `x$1(1)`, a `Box` of a function:

```
Found:    (x$1: (String, Box[(origin^{any}, Cap^{any}) -> Any])) -> String
Required: (m.Operand) => String
Note that capability `any` cannot flow into capture set {}.
```

This is the shape of every `map`, `each` and `fold` in Soundness, which go
through `Mappable` and `Traversable` instances given for `[element, list <:
List[element]]`; it showed in `polyvinyl`, whose tuples hold quoted functions.

## Solution

In `matchParamsAndResult` (`cc/CheckCaptures.scala`), where the expected
parameter type still has variables, it is compared with the parameter's own
type at once:

```scala
val localArgType = globalCapToLocal(argType, Origin.Parameter(param.symbol))
adoptCaptures(param.symbol.info, localArgType)
if hasCapsetVars(localArgType) then
  TypeComparer.noNotes:
    TypeComparer.atomicOp(localArgType <:< param.symbol.info)
```

The comparison is the one made at the end anyway — a closure conforms to a
function type if the expected parameter types conform to its own — so it adds no
requirement; making it early records the limit while it can still be used.
`atomicOp` undoes a comparison which fails, leaving the error to be reported
where it was before.

It needs [`dependbound`](../dependbound/dependbound.md)'s relation of an
inferred type argument to its lower bound to be seen: without that, taking the
pair apart fails first. The patch adds
`tests/pos-custom-args/captures/closure-param-vars.scala`.

## Upstream

`needed-from` #27643 (ee3246d667): before it, `x$1(1)` was already inlined when
captures were checked, and no type argument tied the bound value to the
parameter. Not reported upstream at the time of writing.
