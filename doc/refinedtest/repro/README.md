# Reproduction: a refinement pattern which ignores its TypeTest

`repro.scala` declares a given `TypeTest[Shape, Shape { type Form = Circle }]`
which holds only for a `Round`, and matches a `Round` and a `Square` against
that refinement.

## To reproduce

    scalac -Zrefined-type-tests -d out repro.scala
    scala -cp out Test

prints

    circle other

Without `-Zrefined-type-tests` the instance is not consulted, as upstream has
it. The compiler warns that the type test "cannot be checked at runtime", and
the program prints

    circle circle
