# Reproduction: typetestgiven

No flags are needed (`-Werror` only turns the warning into a failure).

## The warning

`exhaustive.scala` has two opaque types, each with a `Typeable` instance which
does the same thing. `Text`'s is a given with a body; `Word`'s is an alias
given:

```scala
given typeable: Typeable[Text]:
  def unapply(value: Any): Option[value.type & Text] = …

given typeable: Typeable[Word] = new Typeable[Word]:
  def unapply(value: Any): Option[value.type & Word] = …
```

and the same match on each:

```scala
def text(value: Text | Trouble): Int = value match
  case trouble: Trouble => 1
  case content: Text    => 2
```

```
scalac -Werror -d . exhaustive.scala
```

Without the patch the match on `Text` is reported, and the one on `Word` is
not:

```
-- [E029] Pattern Match Exhaustivity Warning: exhaustive.scala:31:39
31 |def text(value: Text | Trouble): Int = value match
   |                                       ^^^^^
   |                              match may not be exhaustive.
   |
   |                              It would fail on pattern case: _: Lib.Text
```

With the patch neither is, and the program prints `2 1 2 1`.

## The crash

`matchtype.scala` is upstream's `tests/pos/i19692.scala` with the type test as
a given with a body, where the original has it as a parameter of the trait:

```scala
trait Tests:
  type B

  given test: TypeTest[Int, B]:
    def unapply(value: Int): Option[value.type & B] = None

  type M[U <: Int] = U match
    case B => String

  def m(t: Int): M[Int] = t match
    case _: B => "hello"
```

```
scalac -d . matchtype.scala
```

Without the patch the compiler crashes in the typer:

```
Exception in thread "main" scala.MatchError: UnApply(Select(Select(This(Ident(Tests)),test),unapply),List(),List(Ident(_)))
	at dotty.tools.dotc.typer.Typer.isMatchTypeShaped$1$$anonfun$3(Typer.scala:2541)
```

With the patch it compiles.

Upstream's compilers do both from 3.9.0 on (3.9.0, 3.10.0 and 3.10.1 were
tried).
