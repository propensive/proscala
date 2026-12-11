# Keep the class a specialized trait extends as its specializations' superclass

Stops the backend crashing on a specialized inline trait which extends a class, by giving each specialization of the trait the same superclass as the trait.

Always on: it only turns a compiler crash into a compiled program.

## Context

An *inline trait* is a trait whose body is copied into each class that extends
it. A *specialized* inline trait has a type parameter marked `Specialized`, and
for each type it is used at — `Holder[Int]`, say — the compiler makes a second
trait, `Holder$$sp$scala$Int`, which declares the trait's members at that type:
`def first: Int` in place of `def first: A`. A class extending `Holder[Int]`
gets the body copied in at `Int`, and implements both traits, so that a caller
which knows it has a `Holder[Int]` calls `first` without boxing.

The reference page for inline traits says that they "may extend classes and
ordinary traits". A trait which extends a class is an old feature of Scala: the
class is the trait's *superclass*, the first of its parents, and every class
which mixes the trait in must extend that class too. On the JVM a trait is an
interface, which can have no superclass but `Object`, so erasure replaces the
first parent of every trait by `Object` and keeps the rest as its interfaces.

## The problem

```scala
import scala.language.experimental.inlineTraits
import scala.language.experimental.specializedTraits
import scala.specialize.Specialized

abstract class Base[A]:
  def first: A

inline trait Holder[A: Specialized](value: A) extends Base[A]:
  def first: A = value

final class IntHolder extends Holder[Int](1)
```

Compiled with `-experimental`, this crashed:

```
assertion failed: Invalid interfaces in LHolder$$sp$scala$Int;: List(LHolder;, LBase;)
	at dotty.tools.backend.jvm.ClassBType.checkInfoConsistency(BTypes.scala:692)
```

The specialization was made with `Object` as its first parent, then the trait
it specializes, then that trait's own parents — the class among them:

```scala
inline trait Holder$$sp$scala$Int() extends Object, Holder[Int], Base[Int]
```

`Base` was no longer first, so erasure did not take it for a superclass, and it
reached the backend as an interface of `Holder$$sp$scala$Int`, which a class
cannot be. Extending a trait instead of a class was fine, and so the usual
workaround was to split the class in two: a trait for the inline trait to
extend, and a class for each concrete class to name first.

## The solution

In `DesugarSpecializedTraits.newInterfaceTrait` (`SpecializeInlineTraits` since
upstream #27612), the specialization keeps the
first parent of the trait it specializes as its own first parent, in place of
`Object`:

```scala
val superClassParent :: traitParents = specialization.symbol.denot.info.parents.map(tm(_)): @unchecked
val inheritedParents = traitParents.filterNot(_.typeSymbol == defn.ObjectClass)

val parents = superClassParent
              :: AppliedType(specialization.symbol.typeRef, specialization.specialization)
              :: inheritedParents
```

For a trait which extends no class that parent is `Object`, as before. For
`Holder` it is `Base[Int]`, and the specialization is what the same trait
written by hand would be:

```scala
inline trait Holder$$sp$scala$Int() extends Base[Int], Holder[Int]
```

Erasure then does for it what it does for any trait, and the interface is
`Holder$$sp$scala$Int extends Holder`. The places in `Erasure` and
`TypeErasure` which rely on the order of these parents rely on the first being
the superclass and the second the original trait, which still holds.

An anonymous class of such a trait, `new Holder[Int](1) {}`, has `Base[Int]()`
as its first parent call rather than `Object()`, so it is not one of the
*simple* anonymous classes which are replaced by a generated implementation
class: it gets the trait's body copied in, as a named class does. (Before
[scala/scala3#27648](https://github.com/scala/scala3/pull/27648) — on 3.10.0,
3.10.1 and 3.10.2 — an anonymous class of a specialized trait may have no
parent but the trait, and one of a trait which extends a class is refused.)

## Relevance to Soundness

Soundness's unboxed hash table is a specialized inline trait which has to be a
`scala.collection.immutable.Map`. Without this patch it could not extend
`AbstractMap`, the class which the standard library's maps share, and so the
trait extended `Map` while each concrete class extended `AbstractMap` and then
the trait. With it, the trait can extend the class itself.
