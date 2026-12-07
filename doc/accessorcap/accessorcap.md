# Do not charge a consumed value for an accessor's capability made elsewhere

Makes capture checking of a file independent of which other files are compiled with it, where they use a class from a library whose constructor parameter has a capability in its type.

## Context

Under capture checking a `^` in a declared type stands for a *root capability*:
something unknown that the value may hold. Each declaration gets its own, and
each has an **owner**, which says where it lives. The owner decides what the
capability may flow into, and whose business it is: a use of a capability owned
outside a closure, a method or a class is charged to that closure, method or
class, which must be allowed to capture it.

The `Setup` phase creates these capabilities, when it gives the type of a symbol
its capture-checking form. It does that lazily, the first time the symbol's type
is asked for, and the owner it uses is taken from the context:

```scala
val symCtx = if sym.isOneOf(TermParamOrAccessor) then ctx else ctx.withOwner(sym)
```

A field or a method owns the capabilities in its own type. A parameter does not:
it takes the context's owner. That is right for a parameter of a method, whose
type is transformed while its method is set up. It was applied to a **parameter
accessor** of a class too — the field a constructor parameter becomes:

```scala
class Bits(private val words: Array[Long]^) extends caps.Mutable
```

Where `Bits` is compiled in the same run before anything uses it, its accessors
are transformed while the class is set up, and the context's owner is the class.
Where it comes from a library, or from a later file, nothing sets the class up
first: the type of `words` is transformed when the first definition to need it
is checked, and that definition — a local value in some method, in whatever
file comes first — becomes the owner of the capability in `words`'s type.

There is only one such capability, so from then on every value of type `Bits`,
anywhere in the run, carries a capability belonging to that one definition.

## How to reproduce

[`repro/`](repro/). A library has `Bits`, with

```scala
object Bits:
  def apply(): Bits^ = new Bits(new Array[Long](8))
  def freeze(consume bits: Bits^): Bits^{} = caps.unsafe.unsafeAssumePure(bits)
```

and two files use it, neither referring to the other:

```scala
object Tests extends Suite:                 object Second:
  def run(): Unit =                           def run(): Unit =
    test("a frozen filter keeps its bits"):     val bits = Bits()
      val bits = Bits()                         val frozen = Bits.freeze(bits)
      val frozen = Bits.freeze(bits)
      frozen.get(1)
```

Each compiles alone. Compiled together, the second of them fails:

```
-- [E223] CaptureChecking Error: tests.scala:14:31
14 |      val frozen = Bits.freeze(bits)
   |                               ^^^^
   |Reference `any` is not included in the allowed capture set {}
   |of the enclosing object Tests in package app.
   |where:    any is a root capability classified as Unscoped in the type of value words
```

Consuming `bits` uses everything `bits` holds, the capability of its `words`
among it. In the first file that capability is owned by the first file's own
`bits`, and is local. In the second file it is still owned by the first file's
value, so it is a reference to something outside, and is charged to each
enclosing closure, then the method, then the object, which captures nothing.

Soundness met it in `ulysses`: adding a test file which froze a `BloomFilter`
made the unchanged test suite beside it fail, though not when the new file was
added to an existing build incrementally.

## Solution

The capability is left where it is, and is no longer charged when a value is
consumed. `recheckArg` charges the deep capture set of an argument passed to a
`consume` parameter; it now leaves out a root capability which was made for a
parameter accessor of a class under some definition outside that class:

```scala
def isStrayAccessorCap(c: Capability) = c match
  case c: LocalCap =>
    c.origin match
      case Origin.InDecl(sym, _) =>
        sym.is(ParamAccessor) && sym.owner.isClass && !c.owner.isContainedIn(sym.owner)
      case _ => false
  case _ => false
val consumed = argType.deepCaptureSet.filter(!isStrayAccessorCap(_))
markFree(consumed, arg)
```

In the set it stands for what the consumed value itself holds, and that is
charged already, as the value. Where the class is set up first — compiled in
the same run, ahead of its uses — the set has no such element at all, so this
is what the checker does when nothing has gone astray.

Making the class the capability's owner, so that there is nothing stray, was
tried first, and is not what the patch does. It fixes this reproduction, but it
makes Soundness's `hieroglyph` fail: a closure taking a `Vector`, whose
constructor has an array parameter, is then refused, because a capability of
the class `Vector` cannot enter the capture refinement of the closure's
parameter. That code compiles today only because the capability happens to
belong to something nearby. Which definition owns it is still an accident of
order; the patch removes the one place where the accident was seen to change
whether a program compiles.

The patch applies from 3.10.0 on. The 3.9 line has the same code in `Setup`,
but the reproduction compiles there in every order. Upstream's 1,128
capture-checking tests give the same results with the patch as without.
