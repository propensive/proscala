# Take a capability in a capture set argument for an access through its definition

Lets a capability be named in a capture set argument, written or inferred, without separation checking taking that for an access to what the capability's own definition hides.

Always on: it only turns programs that upstream rejects into accepted ones.

## Context

Separation checking makes sure that a capability which has been hidden is not
used behind the back of what hides it. A definition hides capabilities:

```scala
val ref: Ref^ = Ref()
```

The `^` of `ref`'s type stands for a fresh capability, the one the new `Ref`
is, and from here on the only way to it is `ref`. So when a later expression
uses capabilities, the checker goes back through the definitions before it and
reports any whose hidden capabilities the expression touches — *unless the
access is through that definition*. `ref.set(1)` touches what `ref` hides, and
is of course allowed.

The checker knows an access through a definition by the tree it is looking at:
each use is charged to a tree, and a tree `ref`, `ref.set` or `ref.x.y` has the
*root* `ref`. Definitions are checked back as far as the root's own, and no
further.

A capability does not have to be charged to such a tree, though. A method can
take a capture set as a parameter,

```scala
def read[C^](ref: Ref^{C}): Int = ref.get
```

and at a call `read[{ref}](ref)` — or `read(ref)`, where `{ref}` is inferred —
the capabilities of the capture set argument are charged to the type
application `read[{ref}]`. Its root is `read`, a method, so nothing marks the
use as one through `ref`, and the walk back over the definitions reaches `ref`'s
own:

```
Separation failure: Illegal access to {`any` of value ref} which is hidden by the previous definition
of value ref with type Ref^.
```

The definition of `ref` is being protected from `ref`.

## Reproducing it

```scala
import language.experimental.captureChecking
import language.experimental.separationChecking
import caps.*

class Ref extends Mutable:
  private var value = 0
  def get: Int = value
  update def set(next: Int): Unit = value = next

def read[C^](ref: Ref^{C}): Int = ref.get
def either[C^](first: () ->{C} Unit, second: () ->{C} Unit): Unit = first()

def test(): Int =
  val ref = Ref()
  val a = read(ref)                             // error
  ref.set(a)
  either(() => ref.set(1), () => ref.set(2))    // error
  read[{ref}](ref)                              // error
```

Every upstream with separation checking reports the three errors, 3.9 and 3.10
alike. Soundness met it when its signatures began to say, with a shared capture
set parameter, that two closures may use the same capabilities because only one
of them runs:

```scala
extension [value, cap^](optional: Optional[value])
  inline def lay[value2](inline alternative: ->{cap} value2)(inline lambda: value ->{cap} value2)
  :   value2
```

Until upstream #27643 a call of an inline method was checked only after it had
been inlined, when no type application was left.

## Solution

`SepCheck` now records, for each type application it meets, the capabilities of
its capture set arguments against the tree they are charged to (the argument,
or the function where the argument was inferred). The walk back over the
previous definitions (`checkPrevious`, in `checkUse` of `cc/SepCheck.scala`)
carries the used capabilities with it, and at each definition leaves out those
which came from a capture set argument and are paths from that definition —
which is what an access through it is:

```scala
val used1 =
  if capsetArgs.isEmpty then used
  else used.filter: ref =>
    !capsetArgs.contains(ref) || (ref.pathRoot match
      case root: TermRef => root.symbol != prevDef.symbol
      case _ => true)
val usedPeaks1 = if used1.size == used.size then usedPeaks else used1.allPeaks
if !prevDef.hiddenPeaks.sharedPeaks(usedPeaks1).isEmpty then
  sepUseError(tree, prevDef, used1, prevDef.hidden)
else if !used1.isEmpty then checkPrevious(prevDefs1, used1, usedPeaks1, all && same)
```

Only those: a capability is charged to a tree with another root for other
reasons too, and there the error is meant. The argument of a `consume`
parameter is one — `freeze(Box(ref))` gives up `ref` inside a box, which is an
access to what `ref` hides, and upstream's `sep-freeze-boxes.scala` expects
exactly that error.

The walk is begun only when some previous definition hides something that is
used, so upstream reports reaching its end without a clash as an internal
error. Once a capability has been left out that is how the walk should end —
the definition which hid it was the one it is a path from — so `all` records
whether every used capability is still being looked for, and the end of the
walk is an error only then.

What is left out at `ref`'s definition stays left out for the definitions
before it, exactly as the walk already stopped at the root's definition for a
tree with a root: those were checked when `ref` was defined. Definitions
*after* `ref`'s are met first, with `ref` still among the used capabilities, so
a later definition which hides `ref` — `val other: Ref^ = ref` — still makes a
use of `ref` in a capture set argument the error it should be.

None of upstream's capture checking tests changes its result. The patch adds
`tests/pos-custom-args/captures/capset-arg-use.scala`.

## Upstream

Not a regression: present wherever separation checking is. The patch is
written against the walk as scala/scala3 #27796 (cc4f8c2325) left it, and is
carried from there on; Soundness first needs it after #27643, which is earlier
on the same line. Not reported upstream at the time of writing.
