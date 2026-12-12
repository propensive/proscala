# Match a `Spreadable` result of `unapplySeq` as a sequence

Lets an `unapplySeq` answer a collection which is not a `scala.Seq`, where its author gave that collection a `scala.Spreadable` instance, so that a sequence pattern can be written over an extractor whose result is an opaque collection.

Enabled by `-Zspreadable-varargs`, the flag of [spreadable](../spreadable/spreadable.md), on which this patch builds; without it, upstream's code runs at every site this patch touches. It only accepts patterns which are otherwise rejected.

## Context

A sequence pattern, `case Apply(function, first, rest*)`, is matched against the
result of `Apply.unapplySeq`. That result — directly, as the last element of a
product, or as the `get` of either — must have these members:

```scala
def lengthCompare(len: Int): Int   // or: def length: Int
def apply(i: Int): T
def drop(n: Int): scala.Seq[T]
def toSeq: scala.Seq[T]
```

Soundness hides the standard collections behind opaque aliases, so that only
its own API is visible:

```scala
opaque type Series[+element] = Vector[element]
```

Outside its own file a `Series` has none of those members, so an extractor in
such a library has had to answer a `scala.Seq`, the one place its signatures
named one:

```scala
object Apply:
  def unapplySeq(call: Call): (Term, scala.Seq[Term]) = ...
```

[spreadable](../spreadable/spreadable.md) met the same problem for a vararg
splice, `f(series*)`, with a permission: a `Spreadable[Series[e]]` instance,
written where the alias is transparent, says that a `Series` may be read as the
`Vector` it is. This patch consults the same permission for a pattern.

## Reproduction

`Series` is as above, with its instance; see [`repro/`](repro/).

```scala
object Apply:
  def unapplySeq(call: Call): (Term, Series[Term]) = (call.function, call.arguments)

def describe(term: Term): String = term match
  case Apply(Name(function), Name(first), rest*) => s"$function($first, +${rest.length})"
  case _                                         => "other"
```

Without the patch, instance or no instance:

```
(Term, defs.Series[Term]) is not a valid result type of an unapplySeq method of an extractor.
```

## Solution

Where an `unapplySeq` is typed for a pattern (`typedUnApply`, in
`typer/Applications.scala`) and its result is **not** already a sequence
match, the collection in it is looked for in four shapes: the result itself, the
last element of a tuple, and either of those in an `Option` or a `Some`. If a
`Spreadable` instance is found for it, the pattern is matched against the
result with that collection spread, exactly as the splice spreads it:

- If the collection is a sequence underneath — seen through its opaque
  aliases — the whole result is **cast**: `(Term, Series[Term])` to
  `(Term, Vector[Term])`. Nothing is called and nothing allocated.
- Otherwise `spread` converts it, and the tuple or option which held it is made
  again around what `spread` answered.

A result which is a sequence match already is left alone, without a search, so
no pattern which compiles today is elaborated differently; nor is one whose
collection has no instance, which is rejected as before.

The difficulty is where to put that. A typed pattern is an `UnApply(fun,
implicits, patterns)`, and three later readers work out the sequence match
again from the type of `fun`: the pattern matcher, the exhaustivity checker,
and a compiler which reads the body of an inline method from TASTy. None of
them can search for an instance. So the elaboration is put in `fun` itself:

```scala
{ class $anon { def unapplySeq(x: Call): (Term, Vector[Term]) =
    Apply.unapplySeq(x).asInstanceOf[(Term, Vector[Term])] }
  new $anon
}.unapplySeq
```

This is the form upstream already gives an `inline` `unapply` and the
extractor of a Java record, so every reader finds an `unapplySeq` with a valid
result and needs to know nothing of `Spreadable`; and the `InlinePatterns`
phase, which exists to remove such wrappers after pattern matching, removes
this one. The compiled code is a call of `Apply.unapplySeq` and a cast; no
class is emitted. Context arguments of the `unapplySeq` are applied inside the
wrapper.

Three places learn of the wrapper:

- The **retyper**, which types the body of an inline method again where it is
  inlined, would hide a block which ends in an instance of a local class behind
  an ascription to `Object`, after which `unapplySeq` cannot be selected from
  it. It leaves this block as it is.
- **Exhaustivity** counts two patterns as being of the same extractor only if
  they name the same method, and each pattern has a wrapper of its own. Two
  wrappers of one `unapplySeq` are taken for that `unapplySeq`, so that
  `case Contents(head, _*)` and `case Contents()` cover a selector together, as
  they would over a `Seq`; and a counter-example names the extractor.
- An **inline method** is warned that an anonymous class in its body is
  duplicated wherever it is inlined. This one is not, since it is not.

## What is left as upstream has it

- The variable of `rest*` is a `Seq[T]`, as it always is, and not the
  collection the extractor answered:
  [gatherable-patterns](../gatherable-patterns/gatherable-patterns.md) chooses
  its type.
- A collection in a product which is not a tuple (a case class whose last field
  is a `Series`) or in a `get`-match type other than `Option` and `Some` is not
  spread: there is no general way to make such a value again.
- An instance whose `Out` is an `Array` permits a splice, but an `Array` is no
  sequence match, and the pattern is rejected.
- A `transparent inline` `unapplySeq`, which is inlined into a wrapper of the
  same kind, is not spread.
