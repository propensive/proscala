# Reproduction: the members of the primitive classes as extension methods

`shadow.scala` gives `Int` two extension methods with the names of two of its
members, `+` and `toLong`, which answer `-1` and `None`, and calls them.
`safe.scala` gives it ones which are of use: a `+` which is `None` where the
sum does not fit, a `/` which is `None` for zero, and a `*` which is the
primitive operation. `direct.scala` uses `+` and `toLong` with nothing in
scope; `views.scala` uses `abs`, `until` and `compareTo`; `kept.scala` uses
what is not hidden; and `misuse.scala` asks `scala.Primitive` to add a number
to a `Boolean`.

## To reproduce

    scalac -Zbare-primitives -d d shadow.scala
    java -cp d:<the compiler's classpath> Shadow

prints

    -1 None

Without `-Zbare-primitives` the file compiles too, with a warning for each
extension method,

    Extension method + will never be selected from type Int
    because Int already has a member with the same name and compatible parameter types.

and the members win: it prints `7 3`.

    scalac -Zbare-primitives -experimental -d a safe.scala
    java -cp a:<the compiler's classpath> Test

prints

    None Some(3) None Some(3) 6

(`scala.Primitive` is `@experimental`, hence the flag): `Int.MaxValue + 1`
does not fit, `7 / 0` has no answer, and `2 * 3` is the constant `6`, as its
type says.

With `-Zbare-primitives`, `direct.scala` is rejected,

    + is a member of Int, which -Zbare-primitives hides;
    call scala.Primitive.+ instead

and likewise for `toLong`; so is each line of `views.scala`:

    value abs is not a member of Int, but could be made available as an extension method.

Without it both compile. `kept.scala` compiles either way, and prints
`-3 -3 true`: a literal's sign, the widening of an `Int` to a `Long`, its
conversion to a `java.lang.Integer`, `==` and `!=`, and `&&`, `||` and `!`
are not hidden. `misuse.scala` is an error either way:

    scala.Primitive.+ is not an operation of a primitive class on Int and Boolean
