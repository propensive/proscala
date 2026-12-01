# Reproduction: expansionerror

Compile in **two runs** — the macro first, then its uses — with no special
flags:

```
scalac -d out Macro.scala
scalac -classpath out -d out Use.scala
```

`Macro.scala` defines an interpolator, `q"…"`, as a transparent inline
extension method on `StringContext` whose macro rejects a literal with an
unclosed group. `Use.scala` uses `q"(abc"` twice: as an expression, and as a
pattern.

Without the patch, the expression gets the macro's error and the pattern gets
it three levels down, inside another:

```
-- Error: Use.scala:2:15
2 |  val asTerm = q"(abc"
  |               ^^^^^^^
  |               the pattern (abc is not valid: a group was not closed
-- [E008] Not Found Error: Use.scala:5:9
5 |    case q"(abc" => 1
  |         ^^^^^^^
  |        value q is not a member of StringContext.
  |        An extension method was tried, but could not be fully constructed:
  |
  |            ???
  |
  |            failed with:
  |
  |                the pattern (abc is not valid: a group was not closed
```

With the patch, both are the macro's error, at the position the macro gave:

```
-- Error: Use.scala:2:15
2 |  val asTerm = q"(abc"
  |               ^^^^^^^
  |               the pattern (abc is not valid: a group was not closed
-- Error: Use.scala:5:9
5 |    case q"(abc" => 1
  |         ^^^^^^
  |         the pattern (abc is not valid: a group was not closed
```

Reduced from Soundness's regular-expression literal, `r"…"`
(propensive/proscala#67, propensive/soundness#2565).
