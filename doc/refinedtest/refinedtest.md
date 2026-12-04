# Consult a given TypeTest for a pattern whose type is a refinement

Looks for a given `TypeTest` when the type of a type pattern is a refinement, so that such a pattern is checked at runtime instead of matching everything.

## Context

A type pattern `case x: T` is compiled to a test of the value's class. Where
`T` cannot be tested that way, the typer looks for a given
`scala.reflect.TypeTest[S, T]` and, if there is one, tests with that instead.
It looks, however, only when `T` is a reference to an abstract or opaque type,
or the application of one:

```scala
tree.tpt.tpe.dealias match
  case tpe @ AppliedType(tref: TypeRef, _) if !tref.symbol.isClass && ... => tagged(tpe)
  case tref: TypeRef if !tref.symbol.isClass && ... => tagged(tref)
  case _ => tree
```

A refinement, such as `Shape { type Form = Circle }`, is neither. No instance
is sought; the pattern is compiled to a test of the erased class, which says
nothing about the type member; the compiler warns that the test "cannot be
checked at runtime"; and every value of the class matches.

The same happens to an extractor whose `unapply` takes a refinement, since the
scrutinee must be tested against the parameter's type before it is passed.

Refinements of this kind are how Soundness's macro API describes the shape of
a term: a `Term in Apply` is `Term { type Form = Apply }`, where `Term` is one
opaque type over the compiler's tree. An extractor `Apply.unapply(term: Term in
Apply)` must be guarded by a test of the tree's class, which a `TypeTest`
supplies; upstream ignores it, and the extractor is handed every term.

## Reproduction

[repro/repro.scala](repro/repro.scala) gives a `TypeTest` for a refinement,
which holds only for one class:

```scala
given TypeTest[Shape, Shape { type Form = Circle }]:
  def unapply(shape: Shape): Option[shape.type & Shape { type Form = Circle }] =
    if shape.isInstanceOf[Round]
    then Some(shape.asInstanceOf[shape.type & Shape { type Form = Circle }])
    else None

def describe(shape: Shape): String = shape match
  case _: (Shape { type Form = Circle }) => "circle"
  case _                                 => "other"

@main def Test = println(s"${describe(Round())} ${describe(Square())}")
```

Upstream warns, and prints `circle circle`: the `Square` matched too.

## Solution

Under `-Zrefined-type-tests`, `tryWithTypeTest` has a further case:

```scala
case tpe: RefinedType
if config.Proscala.enabled(config.Proscala.RefinedTypeTests) && !ctx.isAfterTyper && !(tpe =:= pt) =>
  withTag(defn.TypeTestClass.typeRef.appliedTo(pt, tpe)).getOrElse(tree)
```

With the flag the reproduction prints `circle other`, without a warning.

Only a `TypeTest` is sought. For an abstract type the typer falls back on a
`ClassTag`, but a `ClassTag` is synthesized for any type and tests only its
erasure: it would turn the unchecked test into the same test with the warning
suppressed.

Where there is no given `TypeTest` for the refinement, nothing changes: the
compiler synthesizes a `TypeTest` only for a test it can make on the class, so
an uncheckable refinement is still reported as one.

It is gated because code which compiles today, with a `TypeTest` for a
refinement in scope and its warning ignored, would start to apply the test.
