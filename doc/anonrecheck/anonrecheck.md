# Leave a class a specialized trait's members were kept out of unchecked for them

Lets `new A[Int](2) {}`, an anonymous class of a specialized inline trait, compile under capture checking, where it was rejected with "object creation impossible, since def foo: Int in trait A is not defined".

## Context

A **specialized trait** (`-language:experimental.specializedTraits`) is an
inline trait with a type parameter bounded by `Specialized`:

```scala
inline trait A[T: Specialized](val x: T):
  def foo: T = x
```

For each use at a concrete type, the compiler generates an interface,
`A$sp$scala$Int`, and an implementation class, `A$impl$scala$Int`, whose members
are copies of the trait's with `Int` for `T`: an `int` field, and `foo:()I`.
What becomes of a class which extends `A[Int]` depends on its form:

- A **named class**, `class B extends A[Int](1)`, is given copies of the
  trait's members, as a child of any inline trait is.
- A **simple anonymous class**, `new A[Int](2) {}`, with no members of its own,
  is not. It would be the implementation class over again, so
  `Inlines.inlineParentInlineTraits` leaves it empty, and `Erasure` replaces the
  whole expression with `new A$impl$scala$Int(2)`.

Between those two points the anonymous class is, on the face of it, a concrete
class which implements nothing. That does no harm while the trait's members are
concrete: `RefChecks`, which verifies that a concrete class has no unimplemented
members, sees a class inheriting `foo` from `A`. But an inline trait's own
members are not meant to be compiled, since its children hold the code, so
`PruneInlineTraits` — which runs *after* `RefChecks` — empties them and marks
each one `Deferred`.

Capture checking then runs the same verification a second time. Its phase,
`cc.CheckCaptures`, calls `RefChecks.checkAllOverrides` on every class again,
with the types capture checking has inferred, and it comes after
`PruneInlineTraits`. It finds an anonymous class with a deferred `foo` and no
implementation of it, and reports the error. The check is right about what it
sees, and wrong about the program: that class is never instantiated.

Nothing here is particular to the fork; upstream's compiler does the same.

## How to reproduce

[`repro/`](repro/) — `anon.scala`, compiled with `-experimental`:

```scala
import scala.language.experimental.inlineTraits
import scala.language.experimental.specializedTraits
import scala.language.experimental.captureChecking
import scala.specialize.Specialized

object Lib:
  inline trait A[T: Specialized](val x: T):
    def foo: T = x

  class B extends A[Int](1)            // compiles
  val anonymous = new A[Int](2) {}     // error
```

```
-- [E231] Declaration Error: anon.scala:11:18
11 |  val anonymous = new A[Int](2) {}
   |                  ^
   |object creation impossible, since def foo: Int in trait A in object Lib is not defined
```

Without the `captureChecking` import it compiles.

The anonymous form is the one a generic constructor has to use, and it failed
too, for a second class left empty on purpose (`repro/make.scala`):

```scala
inline def make[T: Specialized](x: T): Vec[T] = new Vec[T](x) {}
```

Here the anonymous class extends `Vec[T]`, and `T` is not known until `make` is
called. Copying `Vec`'s members into it would be wasted, and can loop, so
`Inlines` leaves out any parent which still has a type parameter in a
specialized position; the class is specialized in the copy of `make`'s body made
at each call. The error was reported against the definition of `make`, whether
or not anything called it. So a capture-checked library could not offer a
specialized collection through a constructor method, which is what specialized
traits are for.

## Solution

`CheckCaptures` leaves both kinds of class out of its second override check.
The tests are the ones `Inlines.inlineParentInlineTraits` uses to decide not to
copy the trait's members, so the two agree about which classes are empty on
purpose:

```scala
def lacksSpecializedTraitMembers(cls: ClassSymbol, impl: Template)(using Context): Boolean =
  def erasedToImplementation = cls.isAnonymousClass && impl.parents.exists: parent =>
    parent.tpe.stripCapturing match
      case Specialization(spec) =>
        (spec.isSpecialized || spec.isFullySpecializedToTopClassesOrNothing)
        && Specialization.isSimpleAnonymousClass(impl.parents, impl.body, spec)
      case _ => false
  def specializedLater = cls.baseClasses.exists: base =>
    base != cls && base.isInlineTrait && (cls.thisType.baseType(base).stripCapturing match
      case Specialization(spec) => spec.hasSpecializedParams && !spec.isFullySpecialized
      case _ => false)
  erasedToImplementation || specializedLater

def traverse(t: Tree)(using Context) =
  t match
    case t: Template if !lacksSpecializedTraitMembers(ctx.owner.asClass, t) =>
      withCollapsedLocalCaps:
        unifyParamVars(ctx.owner.asClass, t)
        checkAllOverrides(ctx.owner.asClass, OverridingPairsCheckerCC(_, _, t))
    case _ =>
  traverseChildren(t)
```

(`stripCapturing` is needed because, by this phase, the types carry capture
sets, which the `Specialization` extractor does not look through.)

Nothing goes unchecked that should be. `RefChecks` has already checked both
kinds of class, so a member the trait itself leaves abstract is still reported.
The class which stands in for the first kind, `A$impl$scala$Int`, is an ordinary
class in the same tree with the trait's members copied into it, and gets the
override check in full, under capture checking as without; the second kind is
checked in each expansion. An anonymous class with members of its own, or one of
an inline trait which is not specialized, is given the trait's members and is
checked as before.

With the patch the example compiles, and `make[Int](3)` is an instance of
`Vectors$$Vec$impl$scala$Int`, with an `int` field and `head:()I`, as it is
without capture checking.

Before upstream #27648 (3.10.0, 3.10.1 and the `release-3.10.2` branch) every
anonymous class of a specialized trait was left empty, whatever it declared, and
the patch there tests for just that.

The fix is always on: it only accepts programs which were rejected.
