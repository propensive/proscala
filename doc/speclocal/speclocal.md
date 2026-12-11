# Inline the traits of a class which a specialized method call brings with it

Gives a class defined in a specialized inline method the bodies of the specialized traits it extends, where a call of the method left it without them and the program failed when it ran.

Always on: the programs it changes compiled, and failed with an `AbstractMethodError`.

## Context

A *specialized inline trait*, `inline trait Holder[A: Specialized]`, has its
body copied into each class which extends it, at the type the class extends it
at: a class of `Holder[Int]` gets `def first: Int`, and implements the
generated interface `Holder$$sp$scala$Int` which declares it.

That copying cannot be done where the type is not known. In

```scala
inline def make[T: Specialized](x: T): Holder[T] =
  class Local extends Holder[T](x)
  new Local
```

`Local` extends `Holder[T]`, and `T` is known only where `make` is called. So
the compiler holds the body back: `Local` is left empty in `make`, and the
method, being inline and specialized, is expanded at each call with `T`
replaced. The phase `desugarSpecializedTraits` expands these calls; the phase
after it in the same group, `specializeInlineTraits`, copies the bodies of
inline traits into classes.

## The problem

```scala
@main def Test = println(make[Int](9).first)
```

compiled, and failed when run:

```
java.lang.AbstractMethodError: Receiver class local$package$Local$1 does not define or
inherit an implementation of the resolved method 'abstract int first()' of interface
Holder$$sp$scala$Int.
```

The class which the call brought with it, now a class of `Holder[Int]`, never
got the body. The two phases run together over the tree, one node at a time,
and `desugarSpecializedTraits` does its work at the very end, on the whole
compilation unit: by the time it expanded the call, `specializeInlineTraits`
had already passed over the method which contains it, and it never saw the
class the expansion introduced.

One case was provided for. An anonymous class with nothing of its own,
`new Holder[T](x) {}`, is replaced by a generated *implementation class*,
`Holder$impl$scala$Int`, which is made with the body in it. Anything else was
left empty: a local class, as above, or an anonymous class with a member or a
parent of its own — which upstream has accepted since
[scala/scala3#27648](https://github.com/scala/scala3/pull/27648) — or one
whose trait extends a class (see [specsuper](../specsuper/specsuper.md)).

## The solution

In `DesugarSpecializedTraits.transformStatements`, the tree a specialized
method call expands to is given to the phases which follow, as the phase
already does for the traits and classes it generates. Upstream #27612 (on
`main`, in the 3.11 cycle) merged `DesugarSpecializedTraits` into
`SpecializeInlineTraits`, a single phase, and from there on the expansion is
given to its trait inlining, `doTraitInlining`, in place of
`transformFollowingDeep`:

```scala
val inlinedTree = Inlines.inlineCall(tree)(using specializedTraitCtx)
val newInlineCtx = ctx.fresh.setInlineTraitState(
  ctx.inlineTraitState.copyInPhase(InlineTraitState.InlineContext.InlineTraits)
)
transformFollowingDeep(super.transform(inlinedTree))(using newInlineCtx)
```

`transformFollowingDeep` runs `specializeInlineTraits` over the expansion,
which copies the body of `Holder` into `Local` at `Int`. Calls nested in the
expansion are expanded first, by `super.transform`, so each class is met once
with its type arguments known; `specializeInlineTraits` keeps a record of the
classes it has filled, and does not fill one twice. An anonymous class which is
replaced by an implementation class is left alone, as before.

## Relevance to Soundness

Soundness's unboxed collections are specialized inline traits, built by inline
methods which choose a table from their type arguments. A method which returns
an anonymous class of such a trait with a second parent, or of a trait which
extends a class, compiled and then failed at its first call.
