# Reproduction: the rest of a sequence bound as a `Series`

`defs.scala` declares `Series`, an opaque alias over `Vector` with its own
extension methods, and a `Gatherable` instance naming it. `use.scala` matches
sequence patterns whose `rest*` variables are used through `Series`'s API, in a
guard and in a body.

## To reproduce

    scalac -Zgatherable-patterns -experimental -d out defs.scala use.scala
    scala -cp out Test

prints

    1 and 3 more, totalling 9; 1, 2 and 0 more; 0 in all; -1; 0

Without `-Zgatherable-patterns` the variable is a `Seq`, as upstream has it,
and `use.scala` is rejected:

    value total is not a member of Seq[Int]

`missing.scala` is a pattern where no instance is in scope. Its variable is a
`Seq` with the flag and without it, and it compiles either way.
