# Match a quote pattern against a scrutinee which converts to an Expr

Types a quote pattern whose scrutinee is not an `Expr` or a `Type`, but converts to one, as a match on the converted value.

## Context

A macro takes code apart with quote patterns:

```scala
expr match
  case '{ ($left: Int) + ($right: Int) } => '{ $right + $left }
```

A term pattern `'{..}` requires a scrutinee of type `scala.quoted.Expr`, and a
type pattern `'[..]` one of type `scala.quoted.Type`. `typedQuotePattern`
checks this first, and reports anything else as an error:

```
Quote pattern can only match scrutinees of type scala.quoted.Expr
```

A library which gives terms and types a representation of its own therefore
cannot be matched with quotes directly. Soundness's macro API has one type,
`Term`, for what `scala.quoted` splits between `Expr` and the reflection API's
`Term`, and a `Term` converts to an `Expr` implicitly. But an implicit
conversion is never applied to the scrutinee of a pattern, so every quote
pattern had to be wrapped in an extractor which did the conversion:

```scala
term match
  case Quoted('{ ($left: Int) + ($right: Int) }) => '{ $right + $left }
```

## Reproduction

[repro/macro.scala](repro/macro.scala) declares `Term` and `Kind`, which
convert to an `Expr` and to a `Type`, and matches each with a quote:

```scala
class Term[T](val expr: Expr[T])

object Term:
  given toExpr: [T] => Conversion[Term[T], Expr[T]] = _.expr

object Macro:
  def swap(expr: Expr[Int])(using Quotes): Expr[Int] = Term(expr) match
    case '{ ($left: Int) - ($right: Int) } => '{ $right - $left }
    case _                                 => expr
```

Upstream reports the error above for each pattern.

## Solution

The supplementary proscala-library jar has the extractor, once and for all:

```scala
object ExprView:
  def unapply[S, T](scrutinee: S)(using conversion: Conversion[S, Expr[T]]): Some[Expr[T]] =
    Some(conversion(scrutinee))
```

and `TypeView`, the same for `Type[T]` with `T` of any kind. Where the
scrutinee of a quote pattern is not an `Expr`, `typedQuotePattern` types the
pattern as though it had been written `ExprView('{..})`:

```scala
def viewed(view: Symbol): Option[Tree] =
  if !view.exists || pt.isError || !pt.isValueType then None
  else
    val viewedPattern = untpd.Apply(untpd.TypedSplice(ref(view.termRef)), tree :: Nil).withSpan(tree.span)
    Typer.tryEither[Option[Tree]](Some(typed(viewedPattern, pt)))((_, _) => None)
```

Everything else is the typer's ordinary treatment of an extractor. The
conversion is found by the implicit search for `unapply`'s given parameter,
which also infers `T`; the quote is then typed against `Expr[T]`, where it is
an ordinary quote pattern. The variables it binds are `Expr`s, as before.

The attempt is made in a typer state of its own, and discarded if it fails —
most often because no conversion is in scope — so the error in that case is
still upstream's. The extractors are looked up leniently, so a compilation
without proscala-library on its classpath behaves as upstream does.

With the patch the reproduction compiles; `swap(1 - 10)` is `9`, and the
element type of `List[Int]` is found.

The patch is always on: it accepts code which upstream rejects, and changes
nothing for a quote pattern on an `Expr` or a `Type`. `ExprView` and
`TypeView` are `@experimental`, like the rest of proscala-library, so a pattern
which uses them needs `-experimental`.
