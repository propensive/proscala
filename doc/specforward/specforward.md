# Leave a specialized call in an inline body to be expanded where the body goes

Stops the compiler expanding a call of a specialized inline method inside the body of another inline method or an inline trait, where the expansion could not be used from a later compilation run.

Always on: the programs it changes were rejected, with an error that named the method's own evidence parameter.

## Context

An inline method with a `Specialized` type parameter is how code makes a
specialized trait at a type it is given:

```scala
inline trait Cell[K: Specialized, V: Specialized]:
  def first(key: K, value: V): K = key

object Lib:
  inline def make[K: Specialized, V: Specialized]: Any = new Cell[K, V] {}
```

`Lib.make[Char, Float]` is expanded where it is called, and the class
`Cell$impl$scala$Char$scala$Float` is generated for it. These calls are not
expanded by the inliner's own phase but earlier, by `desugarSpecializedTraits`,
which runs before the unit is written to TASTy: it expands every call whose
specialized type arguments name at least one type to specialize on.

The body of an inline method is not compiled to anything. It is kept in TASTy,
and each call, in this run or a later one, takes it from there and replaces
the method's parameters by the call's arguments.

## The problem

A library wants to offer "a cell keyed by `K`, with `Float` values" through
the one definition:

```scala
  inline def forward[K: Specialized]: Any = make[K, Float]
```

`make[K, Float]` names a type to specialize on, `Float`, so
`desugarSpecializedTraits` expanded it — inside `forward`'s body, where `K` is
still a parameter. The expansion holds the call's arguments, here the evidence
`Specialized[K]` which `forward` was given, each wrapped in a marker saying it
was written at the call site and not in `make`'s body.

That marker is what the inliner uses to tell an argument from the code around
it, and it leaves a marked tree alone. Within one run nothing shows: a call of
`forward` is expanded from the body as the typer left it. A later run reads
the body from TASTy, with `make` already expanded in it, and the inliner,
replacing `forward`'s parameters, skips the marked argument. `K` becomes
`Char` everywhere but there:

```
-- [E007] Type Mismatch Error: use.scala:3:18
3 |  val forwarded = Lib.forward[Char]
  |                  ^^^^^^^^^^^^^^^^^
  |                  Found:    (evidence$1 : Specialized[K])
  |                  Required: Specialized[Char]
```

Forwarding every parameter (`make[K, V]`) worked, because that call names no
type to specialize on and was never expanded early. The body of an inline
trait has the same fault: a method of `inline trait Holder[V: Specialized]`
which calls `Lib.make[Int, V]` could not be inherited in a later run.

## Reproduction

[repro/](repro/README.md) is the example above in two runs.

## The solution

In `DesugarSpecializedTraits` (merged into `SpecializeInlineTraits` by upstream
#27612, on `main` in the 3.11 cycle, where `doTraitInlining` takes the place of
`transformFollowingDeep`), the expansion of a specialized call found inside
an inline method, or an inline trait written in source, no longer replaces the
call:

```scala
val expansion = transformFollowingDeep(super.transform(inlinedTree))(using newInlineCtx)
if inInlineBody then
  expansionsInInlineBodies += expansion
  tree
else expansion
```

This is the rule the inliner itself follows for every other inline call: a
call in an inline body is expanded where the body is inlined. For a trait that
is the class which extends it, once the trait's body has been copied in. A
generated interface trait (`Cell$$sp$…`) is an inline trait too, but nothing
is inlined from its body, and calls in it are expanded as before.

The expansion is still made, and is still searched for the specializations it
names, which are generated as they were. They have to be: a method with no
specialized type parameter of its own,

```scala
inline def floats = Lib.make[Int, Float]
```

is expanded by the inliner's phase, after this one, and the class its body
needs would otherwise never be generated.

A call which came with a trait's body is written in the trait's file, which is
not the file being compiled when the class is elsewhere. It is now expanded in
the context of the file it is written in, so its arguments are marked with the
right one. Before, upstream's tree checker (`-Ycheck:all`) rejected that case
even within one run.

## Relevance to Soundness

A collection keyed by a primitive, with values of one fixed primitive type, is
the shape a specialized table in a library takes: the key type is the user's,
the value type is the library's. Without this patch such a library has to
repeat the `new Cell[K, Float] {}` in every method, since only a direct
instantiation survived a compilation boundary.
