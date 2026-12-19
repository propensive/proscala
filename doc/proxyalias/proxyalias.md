# Compare an alias with a stable prefix against a capturing type's parent too

Lets an opaque type seen through the proxy of an inlined method conform to the same opaque type with a capture set.

Always on: it only turns programs that upstream rejects into accepted ones.

## Context

Inlining a method binds each of its parameters to a *proxy*, a `val` whose type
is the argument's. Where a parameter's type has an opaque type as a member, the
proxy's type shows the opaque type's alias, because code inlined from inside
the opaque type's scope must go on seeing through it. So `widening$proxy1.F64`
names the opaque type `internal.F64` — and has, visibly, the alias `Double`.

Is `widening$proxy1.F64` a subtype of `internal.F64`? Yes: they are one type
`F64` selected from two prefixes, and the type comparer settles that in its
first step, by the prefixes, without following anyone's alias. Following the
alias would give the wrong answer, since `Double` is not `internal.F64`.

Under capture checking the type on the right may have a capture set,
`internal.F64^{...}`. An inferred type argument always does: it gets a capture
set variable, even where, as for an opaque type over `Double`, it will be
empty. Now the two sides are not both named types, so the first step does not
apply, and the comparison falls to `secondTry`. That follows the alias on the
left, fails, and — the prefix being a stable path — answers with what lifting
the prefix to `this` gives. It never gets to `thirdTry`, the step in which a
capturing type on the right is taken apart and its parent compared, which would
have brought the question back to the first step.

A compiler from before upstream #27643 accepts the program below, and one from
#27643 on rejects it. Which of the phases that capture checking used to come
after made the difference was not established.

## Reproducing it

```scala
import language.experimental.captureChecking

trait Mul:
  type Self
  type Operand

object internal:
  opaque type F64 <: AnyVal = Double

  object F64:
    trait Widening[right] extends caps.Pure:
      object Multiplication extends Mul:
        type Self = F64
        type Operand = right

    object IntWidening extends Widening[Int]

    inline given intWidening: IntWidening.type = IntWidening

    transparent inline given multiplicable: [right] => (widening: Widening[right])
    =>  (Mul { type Self = F64; type Operand = right }) =
      widening.Multiplication

import internal.*

extension [left](value: left)
  inline def times[right](right: right)(using mul: Mul { type Self = left; type Operand = right }): left = value

def test(x: F64): F64 = x.times(2)
```

```
-- [E007] Type Mismatch Error: widening.scala:29:34
29 |def test(x: F64): F64 = x.times(2)
   |                                  ^
   |         Found:    widening$proxy1.Multiplication.type
   |         Required: Mul{type Self = internal.F64^'s1; type Operand = Int}
```

`left` is inferred, so the `Self` which is asked for is `internal.F64^'s1`; the
`Self` of what the transparent inline given expands to is
`widening$proxy1.F64`. This is the shape of Soundness's `hypotenuse`, where
`F64`'s arithmetic with other numeric types is found through such `Widening`
givens, and every `x*2` failed.

## Solution

In `secondTry` (`core/TypeComparer.scala`), an alias with a stable prefix now
goes on to `thirdTry` in that one case — a capturing type on the right:

```scala
case info1: TypeAlias =>
  if (recur(info1.alias, tp2)) return true
  if tp1.prefix.isStable then
    return tryLiftedToThis1
      || tp2.match
          case CapturingType(_, _) => thirdTry
          case _ => false
```

`thirdTry` compares `widening$proxy1.F64` with the capturing type's parent,
`internal.F64`, which the first step decides by the prefixes; the capture set
is then checked as for any type. Every other right-hand side is answered as
before, so nothing changes outside capture checking, where there are no
capturing types.

None of upstream's capture checking tests changes its result. The patch adds
`tests/pos-custom-args/captures/opaque-proxy-capturing.scala`.

## Upstream

A regression of scala/scala3 #27643 (ee3246d667), which the patch is
`needed-from`. Not reported upstream at the time of writing.
