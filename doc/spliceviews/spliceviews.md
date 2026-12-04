# Let a macro's splice convert its parameters and its result

Accepts, in the body of a macro's top-level splice, a parameter which is a call to a static method and the application of an implicit conversion, so that a macro's implementation need not take and return `Expr`s.

## Context

A macro is an inline method whose body is a splice:

```scala
inline def twice(inline value: Int): Int = ${ Macro.twice('value) }
```

The splice is not compiled like other code. When the macro is expanded, the
compiler *interprets* its body: it finds `Macro.twice` by reflection and calls
it with the quoted parameters. The interpreter handles only a few shapes of
tree, so `Splicer.checkValidMacroBody` rejects everything else when the macro
is defined. The body must be a call to a static method, and each parameter
must be a quote, a literal or an `inline val`.

That rules out an implicit conversion. If `Macro.twice` takes or returns some
type other than `Expr`, to and from which an `Expr` converts, the typer inserts
the conversions and accepts the splice; the check then rejects it, because a
converted parameter is a call and not a quote, and a converted result is the
`apply` of a `Conversion` and not a call to a static method.

Soundness's macro API represents a term by its own type, `Term`, which
converts to and from an `Expr`. Every macro written with it needed a second
method, taking and returning `Expr`s, whose only purpose was to be called from
the splice.

## Reproduction

[repro/macro.scala](repro/macro.scala) has such a type, with a conversion each
way, and a macro implemented in terms of it:

```scala
class Term[T](val expr: Expr[T])

object Term:
  given fromExpr: [T] => Conversion[Expr[T], Term[T]] = Term(_)
  given toExpr: [T] => Conversion[Term[T], Expr[T]] = _.expr

object Macro:
  def twice(term: Term[Int])(using Quotes): Term[Int] = Term('{ ${term.expr} * 2 })

inline def twice(inline value: Int): Int = ${ Macro.twice('value) }
```

Upstream rejects the last line:

```
Malformed macro.

Expected the splice ${...} to contain a single call to a static method.
```

## Solution

The interpreter could already evaluate a parameter which is a call to a static
method — it evaluates parameters by the same method as the body — and only the
check forbade it. The check now accepts such a parameter:

```scala
case Call(fn, _) if isStaticMethod(fn) || isConversion(fn) =>
  checkIfValidStaticCall(tree)
```

and accepts, as the body or as a parameter, the application of a
`scala.Conversion` which a valid call yields. That is the one thing the
interpreter could not do, since a conversion's `apply` is a method of an
instance; it now evaluates the qualifier and applies the result:

```scala
else if isConversion(fn) then
  val conversion = interpretTree(fn.qualifier).asInstanceOf[Conversion[Object, Object]]
  val arg :: Nil = args.flatten: @unchecked
  conversion(interpretTree(arg))
```

`scala.Conversion` is loaded by the compiler's own class loader, whichever
loader the macro's classes come from, so the cast is safe.

Nothing else is admitted: a parameter may not be an arbitrary expression, and
a method of an instance other than a `Conversion`'s `apply` is still rejected.
With the patch the reproduction compiles, and `twice(21)` is `42`.

The patch is always on. It accepts code which upstream rejects, and changes
nothing for a macro which compiles today.
