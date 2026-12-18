# Keep Java's `Object` free of a capture set variable in an inferred type

Lets a value type be passed to a Java varargs parameter under capture checking, so that `String.format("%d", n)` compiles.

Always on: it only turns programs that upstream rejects into accepted ones.

## Context

A Java method's parameter of type `Object` accepts anything a Scala caller has,
an `Int` included. Scala's `Object` does not — `Int` is not an `AnyRef` — so the
compiler reads `Object` in a Java signature as a type of its own,
`FromJavaObject`: an alias of `Object` which the type comparer treats as `Any`
when it stands on the right of a comparison.

Capture checking has to preserve that. Its `Setup` phase rewrites every inferred
type, adding a capture set variable (`T^'s1`) wherever a type could capture
something, and `Setup.decorate`, which adds the variable, steps aside for this
one type:

```scala
if tp.typeSymbol == defn.FromJavaObjectSymbol then
  // For capture checking, we assume Object from Java is the same as Any
  tp
```

But `decorate` is not where the type is first met. The map over an inferred type
*follows aliases* before it decorates, and `FromJavaObject` is an alias: what
reaches `decorate` is `Object` itself, which is not the special type, can
capture, and is given its variable.

An inferred type of `FromJavaObject` arises in exactly one common place. The
arguments of a varargs parameter are gathered into a sequence literal, and the
element type of that literal is inferred from the parameter:

```scala
String.format("%d", n)        // typed as  String.format("%d", [n : Object]*)
```

After `Setup` the element type is `Object^'s1`, the special treatment is gone,
and capture checking — which checks every tree against its type again — finds
that an `Int` is not an `Object`.

## How to reproduce it

```scala
import language.experimental.captureChecking

def decimal(number: Int): String = String.format("%d", number)
```

```
-- [E007] Type Mismatch Error: format.scala:3:54
3 |def decimal(number: Int): String = String.format("%d", number)
  |                                                       ^^^^^^
  |                                                Found:    (number : Int)
  |                                                Required: Object^'s1
```

Any value type does it — `Byte`, `Long`, an opaque alias of one — and so does
any Java method with an `Object...` parameter. An argument which is an `AnyRef`
is unaffected, which is why the bug can go unnoticed: `String.format("%s", text)`
compiles.

The problem is older than its bound says. Upstream has had it since capture set
variables were first added to inferred types; but until upstream #27643 moved
capture checking before inlining, the body of an inline method was never checked
as written, and the code which met the bug — in [Soundness](https://soundness.dev),
`hypotenuse`'s rendering of its bit-pattern types — is inline:

```scala
extension (bitmap: B8)
  inline def hex: Text = String.format("%02x", bitmap).nn.tt
```

So the patch is carried from #27643 on, where it is needed, and not before.

## The solution

The map leaves the alias alone, as `decorate` meant it to be left, in
`Setup.transformInferredType`:

```scala
case tp: TypeRef if tp.symbol == defn.FromJavaObjectSymbol =>
  // Java's `Object` is `Any` to capture checking, as `decorate` has it, and it
  // is that only by its alias: following the alias would give `Object`, with a
  // capture set variable, which a value type does not conform to.
  tp
case _ =>
  addVar(mapFollowingAliases(tp), tp)
```

Nothing is lost by the missing variable. `Any` gets none either: a value passed
to a Java method as an `Object` is not tracked beyond the call, by upstream's own
rule, and the element type of the literal only says what its elements must
conform to.

The patch adds `tests/pos-custom-args/captures/java-object-varargs.scala`.
