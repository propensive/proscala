# Reproduction: specreuse

Two files, compiled in two runs with `-experimental` into two directories, the
second with the output of the first on its classpath:

    scalac -experimental -d lib lib.scala
    scalac -experimental -cp lib -d use use.scala && scala -cp lib:use Test

`lib.scala` has a specialized trait `Cell[K, V]` and makes a `Cell[Char,
Float]`. `use.scala` makes a `Cell[Char, Float]` too, and a `Cell[Int, Float]`.

Without the patch — upstream 3.10.0 and later — `use` holds both
specializations:

    Cell$$sp$scala$Char$scala$Float.class      Cell$$sp$scala$Int$scala$Float.class
    Cell$impl$scala$Char$scala$Float.class     Cell$impl$scala$Int$scala$Float.class

and the two for `[Char, Float]` are in `lib` as well, compiled from another
source: their `SourceFile` attribute, line numbers and TASTy differ.

With the patch, `use` holds only the two for `[Int, Float]`, which `lib` does
not have. The program prints `true` — both modules' cells are of the one
class — and `3`.
