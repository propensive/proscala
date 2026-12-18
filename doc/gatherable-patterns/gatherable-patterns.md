# Bind the rest of a sequence pattern through a `Gatherable` instance

Lets the variable of `rest*` in a sequence pattern be a collection type of the author's choosing, gathered once where it is bound through a `scala.Gatherable` instance in scope, instead of the standard library's `Seq[T]`.

Enabled by `-Zgatherable-patterns` ([zflags](../zflags/zflags.md)); without it, upstream's code runs at every site this patch touches. It uses `scala.Gatherable`, from [gatherable](../gatherable/gatherable.md), in the supplementary `proscala-library` jar; see [compatibility.md](../compatibility.md).

## Context

In a sequence pattern, a variable bound to the rest of the sequence is a
`scala.Seq`, whatever the extractor answered:

```scala
numbers match
  case List(first, rest*) => rest.sum      // rest: Seq[Int]
```

Soundness hides the standard collections behind opaque aliases such as
`Series`, so that only its own total, typeclass-driven API is visible.
[gatherable](../gatherable/gatherable.md) dealt with one of the two places
where the language itself hands such code a `Seq` — the body of a method with
a repeated parameter. This is the other: every interpolator matches
`StringContext(parts*)`, and Soundness's macro library has extractors such as
`Term.Apply(function, arguments*)`, each of which gives its user a `Seq` to be
converted before the library's own methods can be used on it.

## The instance

It is the instance `-Zgatherable-varargs` uses, and one serves both:

```scala
given [e] => (Gatherable[e] { type Out = Series[e] }) =
  new Gatherable[e]:
    type Out = Series[e]
    def gather(elements: Seq[e]): Series[e] = elements.toVector
```

With that in scope and the flag on,

```scala
numbers match
  case List(first, rest*) => rest.total    // rest: Series[Int]; `total` is Series's own
```

The instance is found by ordinary implicit search **where the pattern is
written**, for the type of the sequence's elements. The older syntax,
`rest @ _*`, binds the same way.

Two things differ from a repeated parameter, where a missing instance is an
error:

- **With no instance in scope, the variable is a `Seq`**, as it was. A
  parameter is declared by the author of the module, who chose the flag; a
  pattern may be over any extractor and any element type, and a module which
  turns the flag on should not stop compiling wherever one of them has no
  instance.
- **A rest which is not bound is not gathered**: `case Seq(first, _*)` does
  what it did.

That is also why this is a flag of its own, and not part of
`-Zgatherable-varargs`: code compiled with that flag keeps the variables it
has.

## Reproduction

See [`repro/`](repro/). Without the flag, `rest` is a `Seq`, and

```
value total is not a member of Seq[Int]
```

## Solution

The variable is typed in `typedBind` (`typer/Typer.scala`). Where its pattern
is the rest of a sequence and an instance is found, the variable's symbol is
given the instance's `Out`, and the pattern becomes

```scala
((x: Seq[Int]) => Gatherable.gather[Int](x)(using instance)).apply(rest @ _): _*
```

that is, an `UnApply` whose function is the `apply` of a closure over the rest
of the sequence, with the variable as its one pattern, inside the ascription
which marks the rest of a sequence. A function has no `unapply`, so no pattern
in source has this form: it is the one
[bareany-equality-patterns](../bareany-equality-patterns/bareany-equality-patterns.md)
gives a stable identifier (`tpd.ComparedPattern`), with a pattern to bind what
the closure answers (`tpd.GatheredPattern`).

The conversion has to be a tree of the pattern, and not a note beside it: the
body of an inline method is pickled, and typed again where it is inlined, and
the instance must be the one in scope where the pattern was written.

The pattern matcher (`transform/PatternMatcher.scala`) puts the closure's body
in place of the variable's value, so no closure is made:

```scala
val x33: Seq[Int] = x32.drop(1)
val rest: Series[Int] = Gatherable.gather[Int](x33)(using instance)
```

Nothing else changes. The ascription is what exhaustivity and reachability
look for, so they see the rest of a sequence, as before. As for a repeated
parameter, the elaboration calls the method `Gatherable.gather[T]` rather than
selecting `gather` on the instance, which is what lets an element type capture
a capability under capture checking.

## What it does not do

- **It gathers a `Seq`.** The rest of a sequence is what `drop` or `toSeq`
  answered, and `gather` is given that. Where the extractor answered a
  `Series` (see [spreadable-patterns](../spreadable-patterns/spreadable-patterns.md))
  and the variable is to be a `Series`, the collection is seen as its `Vector`,
  dropped from, and gathered again: an instance for an opaque alias over the
  `Seq` it is given may return it unchanged, but in general `gather` copies.
- **A variable in a quoted pattern**, `case '{ f($xs*) }`, is left as it is.
- **A pattern in an alternative** may not bind a variable, gathered or not.

## Under capture checking

Since upstream #27643 the capture checker runs straight after PostTyper, and
rechecks a match while its patterns are still patterns. The one which gathers
the rest is an `UnApply` whose function is a closure's `apply`, not an
extractor, and `Recheck` must not ask what an `unapply` of that name would give
its sub-patterns (which is an assertion failure, issue 132): it applies the
closure to the rest of the sequence, and matches the one pattern against what
the closure answers.

```scala
val argTypes = tree match
  case ComparedPattern(_) => Nil                    // from -Zbare-patterns
  case GatheredPattern(_, _) => resultType :: Nil
  case _ => unapplyArgTypes(tree, resultType, selType)
```

[`repro2/`](repro2/) is a match which binds the rest by name, under capture
checking.
