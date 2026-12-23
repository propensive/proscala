# Reproduction: specsource

A library and two modules which use it without seeing each other, each
compiled with `-experimental` in a directory of its own:

    scalac -experimental -d lib lib.scala
    (cd a && scalac -experimental -cp ../lib -d out a.scala)
    (cd b && scalac -experimental -cp ../lib -d out b.scala)

`lib.scala` has a specialized trait `Cell[K, V]` and uses no specialization of
it. `a.scala` and `b.scala` each make a `Cell[Char, Float]`, on different
lines, so each run generates

    Cell$$sp$scala$Char$scala$Float.class      Cell$impl$scala$Char$scala$Float.class
    Cell$$sp$scala$Char$scala$Float.tasty      Cell$impl$scala$Char$scala$Float.tasty

Without the patch — upstream 3.10.0 and later — every one of the four differs
between `a/out` and `b/out`, and `javap` says of the first module's

    Compiled from "a.scala"

With the patch the four files are the same bytes in both, and

    Compiled from "lib.scala"
