# Know the type test of a pattern when its instance has a class of its own

Makes a type pattern which is tested by a `TypeTest` given with a body be treated as one tested by any other `TypeTest`: it covers the type it tests for, where the match was said not to be exhaustive, and it may stand in a match typed against a match type, which crashed the compiler.

Always on: a spurious-warning and crash fix. Nothing is rejected which
upstream accepts, and a match which really is not exhaustive is still reported.

## Context

Some types cannot be tested for at runtime: an opaque type, an abstract type
member. A type pattern on one, `case text: Text`, is unchecked unless a
`scala.reflect.TypeTest[S, Text]` is in scope (`Typeable[Text]` is
`TypeTest[Any, Text]`), in which case the compiler uses it. The typer rewrites
the pattern as a call of the instance's extractor:

```scala
case text: Text  ⟶  case text @ typeable.unapply(_)
```

An extractor which returns an `Option` may fail to match, so later phases
have to know this one for what it is: a test which succeeds for every `Text`.
They recognise it by the method which is called:

```scala
fun.symbol == defn.TypeTest_unapply       // the method `TypeTest.unapply`
```

That holds where the instance *has the type* `TypeTest[S, T]`, as a context
parameter or an alias given (`given Typeable[Word] = new Typeable[Word] { … }`)
does: selecting `unapply` on it finds `TypeTest`'s own member.

## The problem

A given with a body is not a value of the type `TypeTest[S, T]`. It is an
object of a class of its own:

```scala
opaque type Text = String

object Text:
  given typeable: Typeable[Text]:
    def unapply(value: Any): Option[value.type & Text] = value match
      case string: String => Some(string.asInstanceOf[value.type & Text])
      case _              => None
```

Selecting `unapply` on `typeable` finds the method defined in that class,
which overrides `TypeTest.unapply` and is another symbol. The comparison
fails, the pattern is taken for an ordinary extractor, and three things follow.

**A spurious warning.** The exhaustivity check asks whether the extractor
*covers* the type of what is matched (`SpaceEngine.covers`). An ordinary
`Option`-returning extractor does not, so:

```scala
def text(value: Text | Trouble): Int = value match
  case trouble: Trouble => 1
  case content: Text    => 2
```

```
match may not be exhaustive.
It would fail on pattern case: _: Lib.Text
```

**The same, for an instance which is not a stable value.** Two patterns use
the same extractor only if it is reached by a stable path, a rule waived for a
type test (`SpaceEngine.isSameUnapply`). A given with type parameters and a
body, `given [T] => Typeable[Many[T]]:`, is a method, so its patterns were
never subtracted from what is left to match.

**A crash.** Where a match is typed against a match type, the typer first
checks that its cases are those of the match type (`isMatchTypeShaped`), with
one case for a typed pattern, one for a type test, and none for any other
extractor:

```
scala.MatchError: UnApply(Select(Select(This(Ident(Tests)),test),unapply),List(),List(Ident(_)))
```

Upstream has all three from 3.9.0 on. Rewriting the given as an alias makes
them go away, and nothing about the two forms suggests that they differ.

## How to reproduce it

[`repro/`](repro/README.md) has the warning, beside the same match on a type
whose instance is an alias given, and upstream's own test of a match typed
against a match type (`tests/pos/i19692.scala`) with its type test as a given
with a body.

Soundness's `Text` is such a type: an opaque type whose `Typeable` is a given
with a body (in `anticipation`). So every match over a union with `Text`,

```scala
def render(value: Text | Unset.type): Text = value match
  case text: Text => text
  case Unset      => t"—"
```

was reported as not exhaustive, and fuel, which is built on Soundness, worked
round it with `@unchecked`, which hides a case that really is missing as well.
This is the second of the three symptoms of propensive/proscala issue 51.

## The solution

`Definitions` gets one question, asked in place of the comparison in each of
the three places:

```scala
/** Is `sym` the `unapply` of a `TypeTest`: `TypeTest.unapply` itself, or a method which
 *  implements it? */
def isTypeTestUnapply(sym: Symbol)(using Context): Boolean =
  sym == TypeTest_unapply
  || sym.name == nme.unapply
    && sym.maybeOwner.derivesFrom(TypeTestClass)
    && sym.allOverriddenSymbols.contains(TypeTest_unapply)
```

The last condition leaves out an `unapply` which such a class merely overloads.

`covers` also has to find the type tested for. It read it from the instance's
type, taking that to be `TypeTest[S, T]`; it now reads the instance's
`TypeTest` base type:

```scala
unapp.prefix.widen.baseType(defn.TypeTestClass).argInfos match
  case _ :: tp :: Nil => scrutineeTp <:< tp
  case _ => false
```

The extractor still covers no more than `T`: the patch's `tests/warn` test
has a match over `Text | Trouble | Int` with no case for `Int`, and one with
the same `Text` pattern twice, and both are reported.

Two more places compare with `TypeTest.unapply`, both in the unused-import
check (`CheckUnused`), and are left alone: no wrong answer was found there
for such an instance.
