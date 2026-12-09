# Reproduction: a stable identifier matched by the extension `==`

`patterns.scala` defines evidence that two types may be compared,
`Comparable`, an extension method `==` which asks for it, and a class `Name`
whose instance ignores case and which defines no `equals`. It then matches a
`Name` against patterns which are stable identifiers: alone, as an alternative
inside `Some(…)`, and in the body of an inline method. `use.scala`, compiled
after it, calls them; the inline method's match is inlined there.
`switch.scala` matches an `Int` against literals.

## To reproduce

    scalac -Zbare-equality -Zbare-patterns -d a patterns.scala
    scalac -Zbare-equality -Zbare-patterns -cp a -d a use.scala
    java -cp a:<the compiler's classpath> Patterns

prints

    true found true false

Each pattern is matched by `Comparable[Name, Name]`, which is what the
compiler checked it against. With `-Zbare-equality` alone the same commands
print

    false missing false false

as the patterns are checked against the instance, and then matched by
`equals`, for which two instances of `Name` are different objects.

    scalac -Zbare-equality -Zbare-patterns -Werror -d b switch.scala

compiles: the match is annotated `@switch`, which would be a warning if a
literal pattern had become a comparison.
