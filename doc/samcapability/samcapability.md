# Find the method a lambda implements beneath the capture set of a capability class's type

Lets a lambda implement a single-abstract-method type which is a capability class with a refinement, such as a typeclass instance `Event is Loggable`.

Always on: it only turns programs that upstream rejects into accepted ones.

## Context

A lambda can stand for an instance of any type with one abstract method — a
SAM type. The type may be refined, and then the method the lambda implements
is the method *as the refined type sees it*:

```scala
trait Sink:
  type Self
  def log(level: Int, event: => Self): Unit

val sink: Sink { type Self = String } = (_, event) => events += event
```

Here `event` is a by-name `String`, because `Self` is `String` in the type
expected. The compiler finds this out with `SAMType`, an extractor which takes
a type apart into the class with the abstract method, the *parent type* an
anonymous class for the lambda would extend — the class with the refinements
of the original type copied onto it — and the method's type seen from that
parent.

Since upstream #27643, capture checking sees the lambda as a lambda, and a new
check, `checkSAMClosure`, makes sure that the anonymous function is a fit
implementation of the method: it compares the function's type with the
method's, parameters and all.

## The problem

`checkSAMClosure` hands `SAMType` the closure's type as capture checking has
it. For most types that is the type the typer saw. But the type of a
*capability class* — one extending `caps.SharedCapability`, say — is given a
capture set wherever it is written, so the type of the closure is

```scala
(Sink { type Self = String })^
```

`SAMType` finds the class through the capture set, but looks for refinements
only at the top of the type, where it now finds the capture set instead. The
parent it builds is the bare class, which is not a subtype of the original, so
it gives up on a parent altogether — and then reads the method's type from the
class itself, where `Self` is still abstract:

```
Found:    (_$1: Int, event: () ?=> String) -> Unit
Required: (level: Int, event²: () ?=> Sink.this.Self) ->'s1 Unit
```

No lambda can have a parameter of type `Sink.this.Self`, so every lambda for a
refined capability class whose method mentions the refined member is rejected,
whatever it does.

In [Soundness](https://soundness.dev) typeclasses name the type they are for
with a member, `Self`, and are written `Event is Loggable` — an alias of
`Loggable { type Self = Event }`. `Loggable` is a capability class, so a logger
written as a lambda is exactly this case:

```scala
given Discovery.Activity is Loggable = (_, _, event) => activity += event
```

## How to reproduce

Compile [`repro/sink.scala`](repro/sink.scala), which holds the `Sink` above
as a capability class, with an upstream compiler from #27643 on. See
[`repro/README.md`](repro/README.md).

## Solution

`checkSAMClosure` takes the capture set off the closure's type before it
deconstructs it (`compiler/src/dotty/tools/dotc/cc/CheckCaptures.scala`):

```scala
tree.tpt.nuType.stripCapturing match
  case SAMType(samType, parent) =>
    ...
```

The capture set plays no part in what follows: the checks made there are on the
anonymous function's own use set, and on its type against the method's. With
the refinements in view, `SAMType` builds the parent `Sink { type Self =
String }` and the method is `(level: Int, event: => String): Unit`.

The comparison itself is unchanged, and a lambda which does not fit is still
rejected — now against the method it really implements
([`repro/leak.scala`](repro/leak.scala)).

The patch adds `tests/pos-custom-args/captures/sam-capability-refined.scala`
and `tests/neg-custom-args/captures/sam-capability-refined.scala`.
