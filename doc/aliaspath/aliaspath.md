# Keep the path of a boxed argument which is named only in the aliases of type members

Lets a capability passed for a type parameter keep its identity in a brand, `Ordinal { type Form = x.type }`, in the rest of the method's type.

Always on: it only turns programs that upstream rejects into accepted ones.

## Context

A dependent method names an earlier parameter in what follows:

```scala
def iterate[T](v: T)(f: Ord { type Form = v.type } => Unit): Unit
```

At a call `iterate(s)(...)` the typer replaces `v` by the argument's path, so
the second parameter is `Ord { type Form = s.type } => Unit`, and the lambda
given for it is typed against that.

Capture checking rechecks the call, and replaces `v` again — by the argument's
*rechecked* type. It keeps the path only if that type is not *boxed*. The
reason is sound: a capability passed where a type parameter is expected is
boxed, charged to nobody until it is unboxed, and if the method's result were
`v.type`, putting the path there would hand the capability back unboxed with no
use recorded (upstream's `i16114.scala`). So for a boxed argument the widened
type goes in instead: `S^{s}`.

In a result *value* that is a careful approximation. In the alias of a type
member it is a different type. `Ord { type Form = S^{s} }` and
`Ord { type Form = s.type }` are unrelated, and no lambda typed with the second
conforms to a function taking the first — whatever it captures:

```
Found:    (o: Ord{type Form = (s : S^)}) ->{s} Unit
Required: Ord{type Form = S^{s}} => Unit

Note that S^{s} does not conform to (s : S^) because S^{s} is boxed but (s : S^) is not.
```

The program was well typed, and capture checking has changed a type which says
nothing about captures.

## Reproducing it

```scala
import language.experimental.captureChecking
import language.experimental.separationChecking
import caps.*

class S extends Mutable:
  update def set(i: Int): Unit = ()

class Ord { type Form }

def iterate[T, C^](v: T)(f: (Ord { type Form = v.type }) ->{C} Unit): Unit = ()
def extent[T](v: T): Ord { type Form = v.type } = new Ord().asInstanceOf[Ord { type Form = v.type }]

extension (s: S^) def put(o: Ord { type Form = s.type }): Unit = s.set(1)

def test(s: S^): Unit =
  iterate(s)(o => s.put(o))      // error
  s.put(extent(s))               // error
```

Every upstream with capture checking rejects both lines. Soundness's indexes
are such brands: an `Ordinal in xs.type` can only index `xs`, so the access
needs no bounds check, and the brands are minted by extensions on anything
`Countable`:

```scala
extension [countable: Countable](value: countable)
  inline def iterate(inline lambda: (Ordinal in value.type) => Unit): Unit
```

Called on a mutable array, `offsets.iterate { index => offsets.at(index) }`,
the receiver is a capability taken for `countable`. Until upstream #27643 calls
of inline methods were checked only after inlining, when `value` had become
`offsets` itself.

## Solution

Where the checker chooses what replaces each parameter (`instArgs`, in
`recheckApplication` of `cc/CheckCaptures.scala`), a boxed argument now keeps
its path too if the parameter is named in the method's result type *only
inside the aliases of type members*, and in no capture set:

```scala
case (nuType @ CapturingType(_, _), arg: Tree)
if arg.tpe.isStable
   && arg.tpe.isTrackableRef
   && (!nuType.hasBoxedCapset || namedInAliasesOnly(arg))
  => arg.tpe
```

`namedInAliasesOnly` walks the result type — the later parameter clauses and
the final result — and accepts an occurrence of the parameter only under the
refinement of a type member, seeing through an alias like `Ordinal in x.type`
to the refinement it stands for. Then no value of the result is the argument,
so nothing is unboxed by naming it, and `i16114.scala`, where the parameter
*is* the result, is rejected as before: it does not meet the condition.

None of upstream's capture checking tests changes its result. The patch adds
`tests/pos-custom-args/captures/boxed-arg-alias-path.scala`.

## Upstream

Not a regression: the same on upstreams before #27643, where a call of an
inline method was not checked until it had been inlined, which is why Soundness
did not meet it. The patch is carried from #27643 on. Not reported upstream at
the time of writing.
