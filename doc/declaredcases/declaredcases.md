# Check a match against the cases a type's companion declares

Lets the companion of a type which is not a sealed class say what the type consists of — values, subtypes, and whatever an extractor matches — so that a match on it is checked for exhaustivity as a match on a sealed class is.

Enabled by `-Zdeclared-cases`. Without it a type member called `Cases` means
nothing, and a match on such a type is checked as upstream checks it: not at
all, or, under `-Ycheck-all-patmat`, with a warning whatever its cases are.

## Context

The exhaustivity check works by subtraction. It takes the type of what is
matched, takes away what each pattern matches, and warns if anything is left.
To take a pattern away from a type it must know two things, both of which a
sealed hierarchy of case classes says by being what it is:

- **what the type consists of**: the children of a sealed class, the two
  sides of a union, the values of an enum;
- **which of those each pattern accounts for**: a case class's own extractor
  always matches an instance of the class.

A type which is not a class says neither. An opaque type is the case which
matters, since its cases need not be types at all. In
[Soundness](https://soundness.dev), `List` is an opaque type over a private
cell, the empty list is a value, and a non-empty list is what an extractor
matches:

```scala
opaque type List[+element] = ListCell[element]
val Nil: List[Nothing] = ListEnd

object `::`:
  def unapply[element](list: List[element]): ConsView[element] = ...
```

There is no type of non-empty lists for `::` to be the extractor of, and an
extractor which can fail to match tells the check nothing about when it does
not.

## How to reproduce

```scala
def size(list: List[Int]): Int = list match
  case Nil       => 0
  case _ :: tail => 1 + size(tail)
```

By default the match is not checked: leave a case out and nothing is said.
With `-Ycheck-all-patmat`, which has every match checked, the complete match
is reported, as the check can take nothing away from `List[Int]`:

```
match may not be exhaustive.

It would fail on pattern case: _: List[Int]
```

So such a type can have its matches unchecked, or have each of them end in a
`case _` or an `@unchecked` which defeats the check for good.

## The solution

The companion of the type declares its cases, in a type member `Cases` which
takes the type's parameters:

```scala
object List:
  type Cases[element] = Nil.type | ::.type
```

For a match on `List[Int]` the compiler applies `Cases` to `Int` and
normalizes the result. Each type of the union is one case, and is one of two
kinds:

- a **proper subtype** of the type matched on, such as the singleton type
  `Nil.type`, standing for the values of that subtype;
- the **singleton type of an extractor**, such as `::.type`, standing for the
  values which the extractor matches.

The complete match now passes, without `-Ycheck-all-patmat` or with it, and an
incomplete one is reported with what it leaves out:

```scala
def few(list: List[Int]): Int = list match
  case Nil         => 0
  case _ :: _ :: _ => 2     // It would fail on pattern case: ::(_, Nil)
```

Because `Cases` is an ordinary type, it can be a match type, for a type whose
cases depend on its arguments:

```scala
object Vec:
  type Cases[size <: Nat, element] = size match
    case Zero    => VNil.type
    case Succ[n] => VCons.type
```

A `Vec[Zero, Int]` then consists of `VNil` alone. Where the match type does
not reduce — `size` is abstract — nothing is declared and nothing is checked.

In the compiler, `SpaceEngine.decompose` gains one case, after all those it
had, which returns the declared cases as the parts of the type. A case which
is an extractor has no type, so it is represented as the type itself with a
marker naming the extractor, and `covers` — which already says that an
irrefutable extractor accounts for the whole of the type it is applied to —
says the same of an extractor and its own marked type:

```scala
|| {
  // A declared case which is an extractor is all that the extractor matches.
  val extractor = DeclaredCases.extractorOf(scrutineeTp)
  extractor.exists && unapp.prefix.termSymbol == extractor.termSymbol && unapp.prefix =:= extractor
}
```

Everything else — nested patterns, cases inside an `Option` or a tuple,
unreachable cases — is the check's existing arithmetic.

## What is taken on trust

Nothing can verify that the declared cases are all there is: that is the
author's claim, as `sealed` is the compiler's. If a value is neither `Nil` nor
matched by `::`, a match which the check passed fails with a `MatchError`.

A declaration which cannot be understood declares nothing, and is warned of
where it is written: a `Cases` which does not take the type's parameters, or
which names something that is neither a proper subtype nor an extractor. The
cases of a match type are not looked at there, being cases only of the types
each of them matches.

A match on an intersection (`List[Int] & Populated`) is checked through the
declared type; one on an abstract type bounded by it is not checked.
