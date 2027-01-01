# Reproduction: the members of `String` as extension methods

`shadow.scala` gives `String` two extension methods with the names of two of
its members, `length` and `charAt`, which answer `-1` and `None`, and calls
them. `text.scala` gives it two which are of use: a `length` which counts
characters where `String.length` counts UTF-16 code units, and a `charAt`
which is an `Option` where `String.charAt` throws. It calls them on a text of
two characters, the second of which takes two code units. `direct.scala`
calls `substring`; `views.scala` uses a `String` as a collection of
characters, three ways; `anything.scala` interpolates an `Object` into a
string, and `interpolate.scala` gives `StringContext` an `s` which takes only
strings; `kept.scala` uses what is not hidden.

## To reproduce

    scalac -Zbare-string -d d shadow.scala
    java -cp d:<the compiler's classpath> Shadow

prints

    -1 None

Without `-Zbare-string` the file compiles too, with a warning for each
extension method,

    Extension method length will never be selected from type String
    because String already has a member with the same name and compatible parameter types.

and the members win: it prints `3 a`.

    scalac -Zbare-string -experimental -d a text.scala
    java -cp a:<the compiler's classpath> Test

prints

    2 Some(a) None

(`scala.Primitive`, through which the two methods reach the members they
replace, is `@experimental`, hence the flag).

With `-Zbare-string`, `direct.scala` is rejected,

    substring is a member of String, which -Zbare-string hides;
    call scala.Primitive.substring instead

and so is each line of `views.scala`:

    value head is not a member of String
    parameter text does not take parameters
    Found:    (text : String)
    Required: Seq[Char]

Without it both compile. So does `anything.scala`, which `-Zbare-string`
rejects,

    s is an interpolator of StringContext, which -Zbare-string hides;
    call scala.Primitive.s instead

while

    scalac -Zbare-string -experimental -d e interpolate.scala
    java -cp e:<the compiler's classpath> Interpolate

prints `hello world`: the literal means the extension method, which would not
have taken the `Object`. `kept.scala` compiles either way, and prints
`abc 3 true`: a constructor, `+`, a static method, `==` and the `length` of a
`CharSequence` are not hidden.
