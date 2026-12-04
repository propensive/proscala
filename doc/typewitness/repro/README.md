# Reproduction: a type witness derived by a given with parameters

`macro.scala` declares `Kind[T]`, a given which derives a `Type[T]` from a
`Kind[T]` in scope, and two macros whose quotes mention a type parameter for
which only a `Kind` is given. `use.scala` calls them.

## To reproduce

    scalac -d out macro.scala
    scalac -cp out -d out use.scala
    scala -cp out Test

prints

    List() (Some(x),List(x))

An unpatched compiler rejects `macro.scala`:

    Reference to T within quotes requires a given scala.quoted.Type[T] in scope

`inside.scala` derives the witness from a value which the quote itself
defines. It cannot be evaluated before the quote, and is the same error with
the patch as without.
