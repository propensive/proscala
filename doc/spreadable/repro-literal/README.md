# Reproduction: a spread repeated literal read back by a macro

`rep.scala` declares `Rep`, an opaque alias over `Seq` with a `Spreadable`
instance, and makes a repeated argument as an `Expr[Rep[T]]`, so that the
term's type names no `Seq`. In `macro.scala` a macro splices one into a call,
`'{ sum(${rep}*) }`, and reads the call back, looking for its arguments with
`scala.quoted.Varargs`. `use.scala` calls the macro.

## To reproduce

    scalac -Zspreadable-varargs -experimental -d out rep.scala
    scalac -Zspreadable-varargs -experimental -cp out -d out macro.scala
    scalac -Zspreadable-varargs -experimental -cp out -d out use.scala

All three compile: the argument of the call is the repeated literal, as it
would be had a `Seq` been spliced.

An earlier version of the patch left the cast which spreads a `Rep` around the
literal, and the macro, finding no literal, reported

    no repeated literal: Typed(TypeApply(Select(Inlined(None, Nil, Repeated(...)), "$asInstanceOf$"), ...), ...)

which in Soundness appeared as "wrong number of arguments" from a macro which
counts the arguments of a call it has generated.
