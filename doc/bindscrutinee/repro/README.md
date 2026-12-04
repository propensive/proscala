# Reproduction: a bound variable which forgets the scrutinee's type

`repro.scala` matches a `Box { type Content = Int }` against an opaque subtype
`Open` of `Box`, which is tested by a given `TypeTest`, and returns the bound
variable where both facts are required.

## To reproduce

    scalac -Zscrutinee-binders -d out repro.scala

compiles. Without `-Zscrutinee-binders` the variable is an `Open` alone, as
upstream has it:

    Found:    (open : Boxes.Open)
    Required: Box{type Content = Int} & Boxes.Open
