# Keep the path of a parameterless method which returns a reference

Lets `self.member` keep its path-dependent type where `self` is a parameterless method declared to return `this.type`.

Always on: it only turns programs that upstream rejects into accepted ones.

## Context

When a member is selected from a qualifier, capture checking has two things to
say about what the result captures: the capture set of the member's declared
type, and the capture set of the qualifier, since a member can capture no more
than the object it belongs to. Where the qualifier's set is the smaller,
`recheckSelect` gives the selection the member's type *with the qualifier's
capture set* — more precise, and usually what makes the code check.

The rewrite builds a capturing type, `C^{qual}`, from the member's widened type.
That is right for a member which returns some `C`. It is a loss for a member
which returns a *reference*: a method declared `def me: this.type` returns
`this`, and `this.me` should have the type `this.type`, from which `me.Self` is
the path-dependent `this.Self`. Rewritten, it has the type `D^{D.this}` — which
captures the same and is no longer a path:

```
Found:    (D^{D.this})#Self
Required: D.this.Self
```

Upstream already leaves a selection alone when it *is* a trackable reference (a
`val`, say). A parameterless method whose result type is one was not covered.

## Reproducing it

```scala
import language.experimental.captureChecking

trait D:
  type Self
  type Form
  inline def me: this.type = this
  def dec(v: Form): Self
  def a(v: Form): Self = me.dec(v)
```

With an ordinary method in place of the inline one, every upstream rejects this.
With the inline method, upstream accepted it until #27643: capture checking ran
after inlining, where `me` had already become `this`. Now the call is checked as
it is written.

Soundness's typeclasses name themselves this way, so that an instance built
from a lambda can refer to the instance it is derived from:

```scala
trait Decodable extends Typeclass, Formal:
  inline def decodable: this.type = this
  def decoded(value: Form): Self

  def map[self2](lambda: Self => self2): (self2 is Decodable in Form)^{this, lambda} =
    value => lambda(decodable.decoded(value))
```

## Solution

One more exception in `recheckSelect` (`cc/CheckCaptures.scala`), beside the one
for a selection which is itself a reference:

```scala
def returnsRef = selType match
  case ExprType(resType) => resType.isTrackableRef
  case _ => false

if noWiden(selType, pt)
    || ...
    || selType.isTrackableRef
    || selWiden.captureSet.isAlwaysEmpty
    || capturesResult
    || returnsRef
then
  selType
```

The selection keeps the type `=> this.type`, and the reference says exactly what
is captured — `this` — so nothing is lost in precision either. Only a
parameterless method whose *declared* result is a reference is affected; a
method returning a class type is rewritten as before.

The patch adds `tests/pos-custom-args/captures/self-type-accessor.scala`.

## Upstream

The limitation is older than the fork; the patch is `needed-from` #27643
(ee3246d667), which exposed it to inline methods. Not reported upstream at the
time of writing.
