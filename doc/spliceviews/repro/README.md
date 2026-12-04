# Reproduction: a macro implemented without `Expr` in its signature

`macro.scala` declares a type `Term` which converts to and from an `Expr`, and
a macro whose implementation takes and returns a `Term`. `use.scala` calls it.

## To reproduce

    scalac -d out macro.scala
    scalac -cp out -d out use.scala
    scala -cp out Test

prints

    42

An unpatched compiler rejects `macro.scala`:

    Malformed macro.

    Expected the splice ${...} to contain a single call to a static method.
