# Give a quote's type capture set variables

Lets a quoted lambda over a capability class have the type that is written for it, by setting up the type of a quote as the inferred type it is.

Always on: it only turns programs that upstream rejects into accepted ones.

## Context

Quoted code is not capture checked: a quote `'{ ... }` is code for another
stage, and only the splices in it run in this one. Capture checking therefore
replaces each quote, in the tree it checks, by a placeholder with the quote's
type — `Expr[T]`, where `T` is the type the typer gave the quoted code.

Until upstream #27643 capture checking ran after quotes had been pickled, and
never saw one. Since then it runs straight after `PostTyper`, and the
placeholder's type is taken as it stands. But a type from the typer says nothing
about captures, and taken as it stands that silence is read as purity: every
function type in it is a pure function, and every class in it captures nothing —
including a *capability class*, whose instances always capture.

The same type, where the programmer writes it, is read differently. `Cap => Int`
written in a signature is an impure function, and its `Cap`, a capability class,
is `Cap^{any}`. So a quote does not conform to its own type, written out.

## Reproducing it

```scala
import language.experimental.captureChecking
import scala.quoted.*

trait Cap extends caps.Control

def m(using Quotes): Expr[Cap => Int] = '{ (c: Cap) => 1 }
```

```
-- [E007] Type Mismatch Error: quote.scala:6:40
6 |def m(using Quotes): Expr[Cap => Int] = '{ (c: Cap) => 1 }
  |                                        ^^^^^^^^^^^^^^^^^^
  |  Found:    scala.quoted.Expr[(c: Cap) -> Int]
  |  Required: scala.quoted.Expr[Cap^{any} => Int]
```

`Expr` is covariant, but a function is contravariant in its parameters: a
function taking a `Cap` which captures nothing is not one taking any `Cap`.
Every quote whose type has a capability class in a position which is not
covariant fails this way, whatever is quoted. Soundness's `polyvinyl` builds its
record readers as quoted lambdas which take the ambient `Tactic`, a capability:

```scala
private type Reading = Expr[(origin, context, Tactic[failure]) -> Any]

val reading: Reading = '{(value, _, _) => $accessor.transform(value, $paramsExpr)}
```

## Solution

The type of a quote is an inferred type like the type of any expression, and
`Setup` now treats it as one (`cc/Setup.scala`):

```scala
case tree @ Quote(body, _) =>
  // Quoted code is not capture checked, but the splices in it are
  val splices = splicesIn(body).map(s => transform(s.expr))
  val quoteType = transformInferredType(tree.tpe, ctx.owner)
  Block(splices, Literal(Constant(())).withType(quoteType).withSpan(tree.span))
    .withType(quoteType).withSpan(tree.span)
```

`transformInferredType` is what gives the inferred type of a `val` its capture
set variables: here it gives one to each function and each class type in the
quote's type, and they are solved against what the quote is used as. Nothing is
claimed about the quoted code, which was not checked before and is not now; the
quote's *type* simply stops claiming that the code is pure.

The patch adds `tests/pos-custom-args/captures/quote-capability-lambda.scala`.

## Upstream

A regression of scala/scala3 #27643 (ee3246d667), which the patch is
`needed-from`. Not reported upstream at the time of writing.
