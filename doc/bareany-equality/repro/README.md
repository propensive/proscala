# Reproduction: `==` as an extension method

`typeclass.scala` defines evidence that two types may be compared,
`Comparable`, and extension methods `==` and `!=` which ask for it, then
compares numbers, text, a class of its own whose instance ignores case, and
text against a pattern which is a stable identifier. `mutable.scala` has the
same extension method and compares two arrays, and an `Int` with a `Long`, for
neither of which there is evidence. `bare.scala` has no extension method at
all. `nulls.scala` has inline ones which are `scala.Universal.equal`.
`hash.scala` overrides `equals` and `hashCode`, `hashes.scala` calls
`hashCode` and `##`, and `hashing.scala` takes its hashes from `Universal`.
`patterns.scala` matches a value against patterns which need no evidence.

## To reproduce

    scalac -Zbare-equality -experimental -d a typeclass.scala
    java -cp a:<the compiler's classpath> Test

prints

    true true true true

(`scala.Universal` is `@experimental`, hence the flag). Without
`-Zbare-equality` the members win and the extension methods are never called:
the third is `false`, as two instances of `Name` are different objects.

With the flag, `mutable.scala` is rejected,

    No given instance of type Comparable[Array[Int], Array[Int]] was found for parameter comparable of method == in the top-level definitions

and likewise for `Comparable[Int, Long]`; and `bare.scala`, with nothing in
scope:

    == is hidden by -Zbare-equality, and no extension method == applies;
    call scala.Universal.equal for the comparison it made

for its `==`, its `!=` and its pattern, which is a stable identifier. Without
the flag both compile.

    scalac -Zbare-equality -experimental -d e patterns.scala
    java -cp e:<the compiler's classpath> Patterns

prints `one three two null none lone red other`. Its only evidence is for
comparing one class of its own, yet a selector of type `Any` is matched against
a literal, a constant, `null`, an object and an enum case: those patterns are
not checked by typing `pattern == selector`.

    scalac -Zbare-equality -experimental -Yexplicit-nulls -d d nulls.scala
    java -cp d:<the compiler's classpath> Nulls

prints `0 4 zero other text`: `text == null` tells the compiler that `text` is
not null afterwards, also in the body of an inline method, where the `==` is
not inlined yet, and `inline if n == 0` is decided when it is compiled, as
they are with the members.

With the flag, `hashes.scala` is rejected,

    hashCode is hidden by -Zbare-equality, as a hash agrees with one equality only;
    call scala.Universal.hashCode for the hash it gave

and likewise for `##`, which is `scala.Universal.hash`; and `hash.scala`,

    equals is a universal member of Any, which -Zbare-equality makes final;
    equality and hashing are defined by a typeclass, and not by overriding it

and likewise for `hashCode`. Without the flag both compile.

    scalac -Zbare-equality -experimental -d f hashing.scala
    java -cp f:<the compiler's classpath> Hashing

prints `true 0 0`: a case class is still given its `equals` and `hashCode`,
which a `java.util.HashSet` calls, and `Universal.hashCode` and
`Universal.hash` are the hashes which were hidden.
