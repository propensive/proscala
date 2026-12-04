# Reproduction: quote patterns on a library's own terms and types

`macro.scala` declares `Term`, which converts to an `Expr`, and `Kind`, which
converts to a `Type`, and matches a value of each with a quote pattern.
`use.scala` calls the two macros.

## To reproduce

    scalac -experimental -d out macro.scala
    scalac -experimental -cp out -d out use.scala
    scala -cp out Test

prints

    9 scala.Int

An unpatched compiler rejects `macro.scala`:

    Quote pattern can only match scrutinees of type scala.quoted.Expr
