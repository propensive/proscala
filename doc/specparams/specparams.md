# Know a specialized trait's type parameters by symbol when substituting them

Makes the specializations of a trait read from the classpath extend its parents at the right types, where they kept the trait's own type parameters and the trait could not be used from a later compilation run.

Always on: the programs it changes were rejected, with a name clash after erasure, an "unknown base type" or an override error.

## Context

For each use of a *specialized inline trait* at primitive types, the compiler
generates an interface trait and, where the trait is instantiated, an
implementation class:

```scala
inline trait Keys[K: Specialized]:
  def defines(key: K): Boolean

inline trait Table[K: Specialized, V: Specialized] extends Keys[K]:
  def defines(key: K): Boolean = true
```

`Table[Int, Float]` gives `Table$$sp$scala$Int$scala$Float`, an interface
whose parents are `Table[Int, Float]` and the parents of `Table` with its type
parameters replaced: `Keys[Int]`, which in turn gives `Keys$$sp$scala$Int`.
The phase `desugarSpecializedTraits` builds these from the trait's symbol: it
takes the trait's parents and self type and maps them, replacing each
specialized parameter by its argument and each unspecialized one by a
parameter of the new class.

The use for a supertrait like `Keys` is code which knows the key type and not
the value type: it can call the table through `Keys[Int]` without boxing the
key.

## The problem

The maps were ordinary `Map[Type, Type]`s, keyed by the type parameters'
references as the trait's symbol gives them, and a type was replaced if it
*was* a key. For a trait compiled in the same run that holds. For a trait read
from TASTy, the `K` in its parent `Keys[K]` is a reference to the same
parameter in a different form — it names the parameter where the key holds its
symbol — and the two are not equal. Nothing was replaced.

So in a later run, `Table$$sp$scala$Int$scala$Float` extended `Table[Int,
Float]` and `Keys[K]`, and everything built on it went wrong in one of three
ways, none of which says what happened:

- a **type test**, `case table: Table[K, V]` in an inline method called at
  `[Int, Float]`: "Name clash between inherited members … have the same type
  `(key: Object): Boolean` after erasure", since `defines` was inherited at
  `K` and at `Int`;
- a **new instance**: "unknown base type `Keys[K] & Keys[Int]` for ancestor
  trait Keys", with no position;
- an **unspecialized** parameter in a parent, `inline trait Table[K:
  Specialized, V] extends Values[V]`: "error overriding method value in trait
  Values of type `=> V & V²`".

A plain reference, with no type test and no instance, compiled, because it
generates nothing.

## Reproduction

[repro/](repro/README.md) shows the first two from a second run.

## The solution

`Specialization.typeParamMap` makes the type map from such a substitution, and
looks a reference up by its symbol:

```scala
def typeParamMap(substitution: Map[Type, Type])(using Context): TypeMap =
  val bySymbol = substitution.map((param, tp) => param.typeSymbol -> tp)
  new TypeMap:
    def apply(tp: Type): Type = tp match
      case tp: TypeRef => bySymbol.getOrElse(tp.symbol, mapOver(tp))
      case _ => mapOver(tp)
```

It replaces the three maps in `DesugarSpecializedTraits` (`SpecializeInlineTraits`
since upstream #27612) which were applied to
types taken from the trait: the one for specialized parameters
(`Specialization.getTypeMap`), and the two which give a generated class its own
copies of the unspecialized ones. The symbol is the same however the reference
is written, so a trait from source and a trait from TASTy now specialize alike.

## Relevance to Soundness

A specialized table in a library is used from other modules by definition, and
a supertrait specialized on the key alone is what lets generic code over keys
avoid boxing. Both of the failing uses — testing a value for the table's type
in an inline method, and making a table — are the first things a client module
does.
