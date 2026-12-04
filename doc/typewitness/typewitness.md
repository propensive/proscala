# Bind a quote's type witness which is not a stable reference

Accepts, as the `scala.quoted.Type[T]` a quote needs for a type `T` it mentions, a given which is not a stable reference, by binding its value to a `val` before the quote.

## Context

A quote may mention a type which is defined outside it:

```scala
def empty[T: Type](using Quotes): Expr[List[T]] = '{ List.empty[T] }
```

`T` is a parameter of the macro's implementation, and is not known until the
macro runs, so the quote cannot name it. The staging phase *heals* the
reference: it finds a given `Type[T]`, here the context bound, and replaces `T`
in the quote with that witness's type member, `evidence.Underlying`. The witness
becomes a parameter of the pickled quote, to be filled in when the macro runs.

Selecting a type member needs a path, so `HealType.tryHeal` accepts the given
only if the implicit search returned a stable reference:

```scala
tag.tpe match
  case tp: TermRef => ... getTagRef(tp)
  case _: SearchFailureType => ... // no given at all
  case _ => report.error(QuotedTypeMissing(tp), pos)
```

A given with parameters is not one. So a witness which is *derived* — by a
library whose macros represent a type by something other than a `Type`, and
which offers a given to turn one into the other — is found, and then reported
as though it were missing.

Soundness's macro API has such a representation, `Type of topic`. A macro
written with it had to declare a witness by hand wherever a quote mentioned one
of its type parameters, for no purpose but to give the witness a name:

```scala
def empty[topic](tpe: Type of topic)(using Quotes): Term of List[topic] =
  given scala.quoted.Type[topic] = tpe.quoted
  '{List[topic]()}
```

## Reproduction

[repro/macro.scala](repro/macro.scala) has a class `Kind[T]` which holds a
`Type[T]`, and a given which derives the one from the other:

```scala
class Kind[T <: AnyKind](val tpe: Type[T])

given witness: [T <: AnyKind] => (kind: Kind[T]) => Type[T] = kind.tpe

object Macro:
  def empty[T](using Kind[T], Quotes): Expr[List[T]] = '{ List.empty[T] }
```

Upstream rejects the quote:

```
Reference to T within quotes requires a given scala.quoted.Type[T] in scope
```

though `summon[Type[T]]` in the same place succeeds. An `inline` or
`transparent inline` given fares no better: staging runs after the typer, when
nothing more is inlined.

## Solution

Where the witness is some other tree, it is bound to a synthetic `val`, and the
quote refers to that:

```scala
case _ =>
  witnessRef(tag) match
    case Some(ref) => getTagRef(ref)
    case None =>
      report.error(QuotedTypeMissing(tp), pos)
      tp
```

The `val` belongs before the quote, at level 0, where the witness's own
arguments are. `CrossStageSafety` collects the witnesses a quote needs while it
transforms `'{..}.apply(quotes)`, and wraps that whole application — the shape
later phases look for — in a block which defines them first:

```scala
case Apply(Select(_: Quote, nme.apply), _ :: Nil) if level == 0 && !hasWitnesses =>
  inContextWithWitnesses(super.transform(tree))
```

A witness of the same type is bound once, however often the quote mentions the
type.

### A given which converts to a witness

That still asks the library for a given `Type[T]` which the search can find, and
a search for a `Type[T]` looks only in the lexical scope and in the implicit
scope of `Type` and of `T`: never in the companion of the library's own type.
The given would have to be imported into every file of macros.

So where no witness is found, the patch looks at the givens already in the
lexical scope, innermost first, for one which an implicit conversion makes a
`Type[T]`:

```scala
private def viewedWitness(reqType: Type): Option[tpd.Tree] =
  ...
  refs(ctx.implicits)
    .filter(ref => ref.symbol.exists && ref.symbol.isTerm && !ref.symbol.is(Method))
    .map(ref => ctx.typer.inferView(tpd.ref(ref).withSpan(pos.span), reqType)(using viewCtx))
    .collectFirst { case success: SearchSuccess => success.tree }
```

A conversion *is* found through the companion of the type it converts from. So
a library says, by declaring `Conversion[Kind[T], Type[T]]` beside `Kind`, that
a given `Kind[T]` is as good a witness as a `Type[T]`, and nothing is imported;
[repro/viewed.scala](repro/viewed.scala) is that case. The converted value is
bound to a `val` as any other witness which is not a stable reference is. This
happens only where upstream reports an error, so it costs a compilation which
succeeds today nothing.

Two witnesses are not bound, and remain the error they were. One is
`Type.of[T]`, which the compiler synthesizes where it finds no given at all:
that is the reference to `T` over again. The other is a witness which refers
to something the quote itself defines, which does not exist yet where the `val`
would be evaluated; [repro/inside.scala](repro/inside.scala) is such a case.

With the patch the reproduction compiles, and its macros expand correctly.

The patch is always on: it accepts code which upstream rejects, and a quote
whose witness is a stable reference is compiled as before.
