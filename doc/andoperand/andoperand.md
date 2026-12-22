# An operand of the left-hand intersection is found before a union is taken apart

Makes `A & B <: A` immediate when `A` is a union, where it used to be decided only after every part of the union had failed against every part of the intersection, which made each selection on some values take a second.

## Context

To decide `S <: T1 | T2`, `TypeComparer` tries `S <: T1`, then `S <: T2`, and
only when both fail does it look at what `S` is made of. To decide
`S1 & S2 <: T` it tries `S1 <: T`, then `S2 <: T`. Neither order is wrong, but
together they are slow for one ordinary question:

```
(A | B | C) & P  <:  A | B | C
```

The answer is yes, because the right-hand side *is* the first operand of the
left. The comparer gets there last. It first asks whether the whole
intersection conforms to `A | B`, which asks whether it conforms to `A`, and to
`B`; each of those fails only after the intersection has been taken apart and
every alternative of *its* union has been compared with `A`. Then the same for
`C`. Then, at last, the intersection is taken apart at the top, and its first
operand is found to be the right-hand side. With eight alternatives, each an
alias or an opaque type of its own, that is hundreds of thousands of
comparisons for one answer, none of them remembered.

An alias makes it worse, because the search is repeated at each layer above the
intersection. An opaque type whose alias is visible is three layers: the type
as named (`Doc.Ast`), the type seen from inside its object (`Doc.this.Ast`), and
the alias. A pattern-bound variable adds more: its type is
`Arr[?] & (root.type & Matchable)`, an intersection around a singleton around
the opaque type.

## How to reproduce it

```scala
object Doc:
  opaque type Ast <: caps.Pure =
    (Str | Integer | Decimal | Bool | Empty | Sequence | Mapping | Absent.type) & caps.Pure

  def f(root: Doc.Ast): Int = root.asMatchable match
    case xs: Arr[?] @unchecked => xs.size + xs.size + xs.size   // and nine more
    case _ => 0
```

Two extension methods are called `size`: one for `Arr`, and a generic one,
`extension [text: Textual](value: text)`. Each `xs.size` tries the generic one,
which gives `text` the lower bound `Arr[?] & Doc.Ast` and then asks whether that
bound conforms to `Doc.Ast`, and so to its alias, and so to the union.
[`repro/`](repro/README.md) has the whole file, and the same file with the
alias as the plain union.

Typer takes 12.3s on the first and 0.7s on the second, on upstream `main`
(`08768bb3bc`); Scala 3.8.1 takes 14.4s. One comparison of `Doc.Ast` with the
union makes 583,000 calls of `TypeComparer.recur`, and the one that starts from
the binder 6.7 million.

## The solution

Where the right-hand side is a union, and before it is taken apart, the
comparer looks for it among the operands of the left-hand side:

```scala
case tp2 @ OrType(tp21, tp22) =>
  ...
  if isOperandOfLeft(tp1, tp2) then return true
  ...
  either(recur(tp1, tp21), recur(tp1, tp22)) || fourthTry
```

`isOperandOfLeft` walks down from the left-hand type through what it stands
for: the operands of an intersection, the type of a singleton, an alias, and an
opaque type's alias where it is visible (`liftToThis`, as the comparer does for
itself later). Each step goes to a supertype, so finding the right-hand side
there proves the comparison.

```scala
def isOperandOfLeft(left: Type, tp: Type, depth: Int = 16): Boolean =
  (left eq tp) || depth > 0 && left.match
    case AndType(left1, left2) => isOperandOfLeft(left1, tp, depth - 1) || isOperandOfLeft(left2, tp, depth - 1)
    case left: TermRef => left.symbol.isCompleted && isOperandOfLeft(left.underlying, tp, depth - 1)
    ...
```

It compares nothing: the right-hand side is looked for by identity, which is
enough because types are shared, and the alias of `Ast` holds the very union it
is compared with. So a miss costs a few steps, where trying the alias early by
an ordinary comparison would have doubled the work of every comparison that
fails. It forces nothing either: the type of a symbol which is not completed is
not asked for. And it constrains nothing, which is the answer `either` prefers:
of two ways to prove a comparison it keeps the one that narrows type variables
less.

The reproduction now makes 30,000 calls of `recur` in all, where the other file
makes 26,000, and typer takes 0.4 to 1.5s on it.

The patch is always on: it changes how long a comparison takes, and not its
answer. Upstream's `tests/pos`, `tests/neg` and capture checking tests give the
same errors, on the same lines, with it and without.

`tests/pos/opaque-union-operand.scala` is the reproduction.

## Relevance to Soundness

Soundness's `ypsiloid` holds a parsed YAML document as

```scala
opaque type Ast <: caps.Pure =
  (YamlString | YamlInteger | YamlDecimal | YamlBoolean | YamlNull | YamlSequence
    | YamlMapping | Unset.type) & caps.Pure
```

The `& caps.Pure` says that a document captures nothing, which a bare union of
opaque arrays does not say. `Yaml.scala` matches on such values throughout, and
selects on the binders. Typer took 31 to 37s on `ypsiloid.core`; with the patch
it takes 5 to 7s, and reports what it did before (issue 148).
