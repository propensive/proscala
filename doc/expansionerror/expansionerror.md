# Report an extension method's failed expansion as it is

Reports the errors of an inline extension method's expansion — a macro's, typically — as they are, where the compiler would have wrapped them in "value … is not a member of …".

## Context

When a selection `qual.name` finds no member `name`, the compiler tries an
extension method of that name, applied to `qual`. It does so in a *nested typer
state*, where errors are collected rather than reported: if the attempt fails,
the errors are thrown away, and the selection is reported as "not a member",
with the first of them quoted as the reason the extension "could not be fully
constructed".

That is right when the extension method cannot be applied — a missing given, an
argument of the wrong type. But a *transparent* inline method is expanded as
soon as it is typed, so its expansion happens inside the nested state too, and
an error which the expansion reports is treated the same way. A macro which
rejects its input, with a message written for the user and a position chosen
for it, is taken for an extension method that could not be constructed.

It does not happen every time. An interpolator used as an expression,
`q"(abc"`, gets the macro's error directly. Used as a pattern,
`case q"(abc" =>`, the same interpolator is the qualifier of a selection of
`unapply`, which has to know what it expands to, and it is expanded on the spot,
inside the nested state.

## Reproduction

An interpolator whose macro checks its literal:

```scala
object Macro:
  def check(context: Expr[StringContext])(using Quotes): Expr[Any] =
    val text = context.valueOrAbort.parts.head
    if text.contains("(") then
      quotes.reflect.report.errorAndAbort(s"the pattern $text is not valid: a group was not closed")
    '{Matcher(${Expr(text)})}

class Matcher(text: String):
  def unapply(scrutinee: String): Boolean = scrutinee == text

extension (inline context: StringContext)
  transparent inline def q: Any = ${Macro.check('context)}
```

used as a pattern:

```scala
text match
  case q"(abc" => 1
```

Upstream says that `q`, which was found, applied and run, is not a member:

```
value q is not a member of StringContext.
An extension method was tried, but could not be fully constructed:

    ???

    failed with:

        the pattern (abc is not valid: a group was not closed
```

The `???` is what a macro which aborts expands to. The mark is under the whole
pattern, whatever position the macro reported. See [repro/](repro/README.md).

Every Soundness literal which can be a pattern is declared this way, and is
used as a pattern more often than not. Kaleidoscope's regular expressions:

```scala
text match
  case r"([a-z" => 1
```

reported, before the patch, that `r` "is not a member of scala.StringContext",
with "the regular expression could not be parsed because a capturing group was
not closed at 5" beneath it.

## Solution

Three small changes in the typer. The patch is always on: it changes no
program's meaning, only which error a rejected one gets.

Where the typer expands an inline call and the expansion reports errors, it
marks the result:

```scala
val inlined = Inlines.inlineCall(tree)
if ((inlined ne tree) && errorCount == ctx.reporter.errorCount) readaptSimplified(inlined)
else
  if errorCount != ctx.reporter.errorCount then inlined.putAttachment(FailedExpansion, ())
  inlined
```

Where an extension method was tried and failed, a marked result means the
method was applied and it is its expansion which failed. The failure which is
remembered for the selection then keeps the errors themselves, with their
positions, and not only the first one's text:

```scala
val reason =
  if !app.isEmpty && app.hasAttachment(FailedExpansion)
  then FailedExtensionExpansion(tree, selectionProto, err.msg, errs)
  else FailedExtension(tree, selectionProto, err.msg)
```

And where the selection is finally reported as not a member, such a failure
shadows that report — its errors are reported in its place:

```scala
err.failedExpansionErrors(qual) match
  case errors @ (first :: _) if !foundWithoutNull =>
    errors.foreach(ctx.reporter.report)
    ErrorType(first.msg)
  case _ =>
    errorType(msg, tree.srcPos)
```

The errors are substituted only at that last point, and not when the extension
fails, because a failed extension is not the end of the search: a conversion of
the qualifier may still give the selection a meaning, and a program which
compiles that way upstream must still compile, without the macro's error. The
patch's `pos` test is such a program.

An extension method which cannot be applied is reported as before, as is every
selection with no extension method at all. The rule covers any error which the
expansion reports, not only a macro's: a `summonInline` which finds nothing, in
a transparent inline extension method, is reported directly in the same way.
