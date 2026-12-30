# Reproduction: declaredcases

`list.scala` is a list as an opaque type, as Soundness has it: the empty list
is a value, `Nil`, and any other list is what the extractor `::` matches. Its
companion declares that those are its cases:

```scala
object List:
  type Cases[A] = Nil.type | ::.type
```

## A match which leaves nothing out

`total.scala` matches both:

```scala
def size(list: List[Int]): Int = list match
  case Nil       => 0
  case _ :: tail => 1 + size(tail)
```

```
scalac -Zdeclared-cases -d . list.scala
scalac -Zdeclared-cases -Werror -cp . -d . total.scala
```

With the flag it compiles without a warning, with `-Ycheck-all-patmat` or
without, and prints `0 2`. Without the flag, a compiler which is asked to
check every match cannot tell that the two cases are all there is:

```
scalac -Ycheck-all-patmat -Werror -cp . -d . total.scala

-- [E029] Pattern Match Exhaustivity Warning: total.scala:4:31
4 |def size(list: List[Int]): Int = list match
  |                               ^^^^
  |                           match may not be exhaustive.
  |
  |                           It would fail on pattern case: _: lib.List[Int]
```

## A match which leaves a list out

`partial.scala` has no case for a list of one element:

```scala
def few(list: List[Int]): Int = list match
  case Nil         => 0
  case _ :: _ :: _ => 2
```

```
scalac -Zdeclared-cases -Werror -cp . -d . partial.scala
```

With the flag the match is checked, and the list it leaves out is named:

```
-- [E029] Pattern Match Exhaustivity Warning: partial.scala:4:30
4 |def few(list: List[Int]): Int = list match
  |                              ^^^^
  |                             match may not be exhaustive.
  |
  |                             It would fail on pattern case: lib.::(_, Nil)
```

Without the flag (and without `-Ycheck-all-patmat`) a match on a type which
is not a class is not checked, and `partial.scala` compiles in silence.

Upstream's compilers behave as described for "without the flag".
