# bareany-equality-patterns

Under `-Zbare-patterns`, a pattern which is a stable identifier is matched by the `==` which is in scope where it is written, in place of `equals`.

## Context

A pattern which is a name — a backquoted identifier, or a `val` or a parameter
whose name begins with a capital — matches a value which is equal to the one
it names. The compiler has always checked such a pattern by typing
`pattern == selector`, and has always matched it with `Any`'s `==`, which is
`equals`.

Under [`-Zbare-equality`](../bareany-equality/bareany-equality.md) those two
part company. `==` is no longer a member of any type, so the comparison which
is typed is an extension method, which asks for evidence that the two may be
compared and decides how; but the comparison which runs is still `equals`:

```scala
val expected: Name = …
name match
  case `expected` => …   // checked with the extension ==, run as expected.equals(name)
```

For a type whose typeclass equality is not its `equals` — a name which is
compared without regard to case, a value seen through a projection, a class
which defines no `equals` — the check says the comparison is meaningful and
then a different one is made. A pattern was the one place left in source where
universal equality was what ran.

This patch depends on `bareany-equality`, as it is that flag which gives a
pattern's `==` another meaning; but its flag is separate, because it changes
the code a match compiles to, where `-Zbare-equality` only changes which
programs are accepted.

## How to reproduce it

```scala
trait Comparable[-Left, -Right]:
  def same(left: Left, right: Right): Boolean

final class Name(val text: String)

given Comparable[Name, Name] = (left, right) => left.text.equalsIgnoreCase(right.text)

extension [Left](left: Left)
  def ==[Right](right: Right)(using comparable: Comparable[Left, Right]): Boolean =
    comparable.same(left, right)

def is(name: Name, expected: Name): Boolean = name match
  case `expected` => true
  case _ => false

is(Name("Two"), Name("two"))
```

With `-Zbare-equality` alone this is `false`: the pattern is checked against
`Comparable[Name, Name]`, and then two instances of `Name` are compared as
objects. With `-Zbare-patterns` too it is `true`.

## The solution

Where the typer checked the pattern by typing `pattern == selector` against a
placeholder and threw the result away, it now types the comparison as the body
of a closure over the selector, and the closure *is* the pattern:

```scala
// case `expected` =>   becomes, as a tree,
UnApply(fun = ((x: Name) => expected == x).apply, implicits = Nil, patterns = Nil)
```

That is the form of a pattern whose extractor returns a `Boolean`, so every
part of the compiler which handles patterns already handles it. The comparison
has to be a tree, and not a note attached to the pattern, because the body of
an inline method is pickled and typed again where it is inlined, in a scope
where the extension method may not be visible at all. The pattern matcher
recognises the form and puts the closure's body in place of the test, so no
closure is made when the match runs:

```scala
case ComparedPattern(test) =>
  val selector = ref(scrutinee).ensureConforms(test.tpe.widen.argInfos.head)
  TestPlan(GuardTest, BetaReduce(test.select(nme.apply).appliedTo(selector)), tree.span, onSuccess)
```

What follows from that:

- **What is the only value of its kind is matched as it was.** A literal, a
  reference to a constant, an object and an enum case are not compared by any
  `==` under `-Zbare-equality`, and are not touched here: a match on literals
  is still a switch, and an object is still matched by being that object.
- **A selector of the identifier's own singleton type is not compared**, as
  before: there is nothing to check.
- **Exhaustivity and reachability are unchanged.** The pattern keeps the
  identifier's type, and is still taken for the set of values of that
  singleton type. So the checks assume of the `==` in scope what they assumed
  of `equals`: that a value matches itself, and that the same pattern matches
  the same values each time. An instance for which `a == a` is false was no
  better served by `equals`.
- **An `inline match` reduces a stable identifier as it did**, by its type.
- **With no extension method in scope**, or without `-Zbare-equality`, the
  comparison which is typed is `Any`'s, and the code is what it always was.
- **A transparent inline `==` which is `Universal.equal`** is inlined into the
  closure's body when it is typed, so such a pattern also compiles to exactly
  what it did.
- **A macro which inspects a match** sees an `Unapply` where it saw an
  identifier.

The flag changes what a match does when it runs. It changes nothing in the
signatures which are pickled, so code compiled with it and without it link as
before; only the body of an inline method which was compiled with it carries
the comparison with it to where it is inlined.

## Under capture checking

Since upstream #27643 the capture checker runs straight after PostTyper, and
rechecks a match while its patterns are still patterns. The closure which a
stable identifier has become is an `UnApply` whose function is the closure's
`apply`, not an extractor, and `Recheck` must not ask what an `unapply` of that
name would give its sub-patterns (an assertion failure, found with issue 132):
it applies the closure to the scrutinee, which checks the comparison's captures,
and has no sub-patterns to go on to. [`repro2/`](repro2/) is such a match.
