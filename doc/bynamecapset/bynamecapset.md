# Make a by-name parameter read from TASTy the function it is checked as

Keeps the capture set of a by-name parameter which is a capture set parameter of its method, when the method is read from TASTy.

Always on: it only turns programs that upstream rejects into accepted ones.

## Context

A by-name parameter may capture: `body: => T` may use any capability, and
`body: ->{c} T` those of `c`. Capture checking does not check by-name types as
such. It checks a by-name parameter as the context function it will become,
`() ?->{c} T`, whose capture set is the parameter's.

In a pickled signature that capture set is an annotation on the result type,
`=> T @retainsByName[c]`, and it is made the function's capture set when the
function type is made. For a method of the run being compiled that happens
early: `Setup` transforms each parameter *symbol*, and the method's type is
then put together from the symbols.

A method read from TASTy is not put together from symbols. Its whole method
type is transformed at once, as an explicit type, and that transformation left
a by-name parameter as it found it; the function was made later, at each call,
when the argument was checked.

That is too late where the capture set is a *capture set parameter* of the
method:

```scala
def either[C^](first: ->{C} Unit)(second: Int ->{C} Unit): Unit
```

A call first replaces `C` by a capture set variable for the call. In a capture
set, that puts the variable's elements in `C`'s place. In the annotation
`@retainsByName[C]` there is no capture set yet, only a type argument, and `C`
becomes the type `CapSet^{...}` — from which the function made afterwards gets
no elements at all. The by-name parameter has become pure, for every `C`.

Until upstream #27643 capture checking ran after `ElimByName`, which had made
functions of the by-name parameters of every method by then, so methods read
from TASTy never arrived in this state. (`inlinebyname` covers the other way an
inline method's by-name parameter read from TASTy lost its captures.)

## Reproducing it

```scala
// lib.scala
import language.experimental.captureChecking
import caps.*

object lib:
  def either[C^](first: ->{C} Unit)(second: Int ->{C} Unit): Unit = first
  inline def inlined[C^](inline first: ->{C} Unit)(inline second: Int ->{C} Unit): Unit = first
```

```scala
// use.scala, compiled against lib's classes
import language.experimental.captureChecking
import caps.*

class Ref extends Mutable:
  update def set(): Unit = ()

def test(ref: Ref^): Unit =
  lib.either(ref.set())(_ => ref.set())
  lib.inlined(ref.set())(_ => ref.set())
```

```
-- [E007] Type Mismatch Error: use.scala:8:20
8 |  lib.either(ref.set())(_ => ref.set())
  |             ^^^^^^^^^
  |             Found:    () ?->{ref} Unit
  |             Required: () ?-> Unit
```

Compiled together, the two files are accepted. The second parameter is there
because it fixes `C`: its function type carries a real capture set, so the
call's variable does contain `ref`, and still the first argument is asked to be
pure. In Soundness this is `Optional`'s `lay`, whose two alternatives share a
capture set parameter because only one of them runs:

```scala
inline def lay[value2](inline alternative: ->{cap} value2)(inline lambda: value ->{cap} value2)
```

## Solution

Where the transformation of an explicit type meets a by-name parameter type
whose result still carries its capture set as an annotation, it now makes the
function type there and then (`cc/Setup.scala`), which is what transforming the
parameter symbol does for a method of this run:

```scala
case t @ ExprType(resType) if variance < 0 && hasByNameCaptures(resType) =>
  this(Recheck.mapExprType(t))
```

`hasByNameCaptures` looks for `@retainsByName`, through any other annotations
on the result. `variance < 0` confines it to parameters; and a by-name
parameter with no such annotation, pure or already a function, is left alone.
With the capture set in place before any call, replacing `C` reaches it like
any other.

None of upstream's capture checking tests changes its result. The patch adds
`tests/pos-custom-args/captures/byname-capset-param`.

## Upstream

A regression of scala/scala3 #27643 (ee3246d667), which the patch is
`needed-from`. Not reported upstream at the time of writing.
