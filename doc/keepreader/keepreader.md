# Keep a capture set read-only where a capturing type is formed over it again

Stops a value whose capture set is empty from calling an `update` method whose signature names a type parameter of its class, on the upstreams which do not yet have upstream's own fix for it.

## Context

Under capture checking with separation checking, a class extending
`caps.Mutable` distinguishes its `update` methods, which may write to the
object's state, from the rest. A value may call an update method only through an
*exclusive* reference. A reference with the capture set `{}` is not one: it is
what `freeze` returns, the promise that nobody can write to the object any more.

```scala
class Bits[element](private val words: Array[Long]^) extends caps.Mutable:
  update def add(value: element): Unit = words(0) = 1L
  update def set(index: Int): Unit = words(index) = 1L

object Bits:
  def apply[element](): Bits[element]^ = new Bits(new Array[Long](8))
  def freeze[element](consume bits: Bits[element]^): Bits[element]^{} =
    caps.unsafe.unsafeAssumePure(bits)
```

Whether a capture set is a writer's or a reader's is a property of the set, its
*mutability*, which starts as `Ignored`. For the type the compiler infers for
`val frozen = Bits.freeze(bits)`, the set is a variable, and it is found to be a
reader's once it is solved and turns out to hold nothing exclusive.

The other way a variable gets its mutability is `associateWithStateful`, which
is called whenever a capturing type is formed over a type extending `Stateful`
(`Mutable`'s parent): such a value may be written through, unless something says
otherwise, so the variable is made a writer's.

```scala
def associateWithStateful()(using Context): CaptureSet =
  mutability = Writer
  this
```

The flaw is in "whenever". A capturing type is formed not only where the
variable is created, but each time the type is mapped to another. Taking a base
type is such a mapping, and the compiler takes the base type of `frozen`'s type
to see a member whose signature mentions a type parameter of the class: `add`'s
`element` has to be seen as `String`. That rebuilt the capturing type over the
same variable, and made it a writer's again, after it had been found to be a
reader's.

## How to reproduce

[`repro/`](repro/) — `frozen.scala`, the class above with:

```scala
def test(): Unit =
  val bits = Bits[String]()
  val frozen = Bits.freeze(bits)
  frozen.set(1)    // rejected, as it should be
  frozen.add("")   // accepted
```

```
-- Error: frozen.scala:18:9
18 |  frozen.set(1)    // rejected, as it should be
   |  ^^^^^^^^^^
   |  Cannot call update method set of frozen
   |  since its capture set {} of value frozen is read-only.
1 error found
```

`set` is refused because nothing about its signature needs a base type, so the
variable is still a reader's when the call is checked. `add` is accepted — and
would be if it were the only call. Anything which avoids the base type, or the
variable, hides the defect: a class with no type parameter, or an ascription
`val frozen: Bits[String]^{} = …`, whose capture set is a constant.

Soundness met it as `BloomFilter.freeze(filter).add(element)`, which compiled
though the frozen filter's type is `BloomFilter[element, algorithm]^{}`.

## Solution

The variable is made a writer's only while nothing is known about it:

```scala
def associateWithStateful()(using Context): CaptureSet =
  if mutability == Ignored then mutability = Writer
  this
```

This is upstream's fix, scala/scala3 #27528, unchanged. It is in upstream from
3.10.2-RC1 on, so the patch applies only to the upstreams before it: the 3.9
line, 3.10.0 and 3.10.1. There it makes Proscala refuse a program which that
upstream accepts. A change of that kind is usually behind a `-Z` flag; this one
is always on, because the program is unsound, and every later upstream refuses
it too.
