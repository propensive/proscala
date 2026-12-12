# Reproduction: a sequence pattern over an opaque collection

`defs.scala` declares `Series`, an opaque alias over `Vector`, and `Chain`, a
class with no relationship to the standard collections, each with a
`Spreadable` instance; and `Sealed`, which has none. `use.scala` defines
extractors whose `unapplySeq` answers a `Series` — alone, as the last element
of a tuple, and in an `Option` — or an `Option[Chain[String]]`, and matches
sequence patterns against them.

## To reproduce

    scalac -Zspreadable-varargs -experimental -d out defs.scala
    scalac -Zspreadable-varargs -experimental -cp out -d out use.scala
    scala -cp out Test

prints

    f(a, +2); f(); applied; other; a+2; none

Without `-Zspreadable-varargs`, `use.scala` is rejected, as upstream rejects it:

    (Term, defs.Series[Term]) is not a valid result type of an unapplySeq method of an extractor.

`refused.scala` matches against an extractor which answers a `Sealed`. With the
flag or without it, that is an error:

    defs.Sealed[String] is not a valid result type of an unapplySeq method of an extractor.
