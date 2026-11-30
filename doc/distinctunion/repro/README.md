# Reproduction: distinctunion

Unions whose members a running program cannot tell apart, and unions which
look as though they might be such but are not.

```
scalac -Zdistinct-unions -d out Indistinct.scala   # four warnings
scalac -Zdistinct-unions -d out Distinct.scala     # none
```

`Indistinct.scala` forms four unions, one for each reason the warning gives:

```
List[Int] and List[String] cannot be told apart at runtime as members of a union:
  both are instances of class List, whose type arguments are erased
Opaques.Text and Opaques.Name cannot be told apart at runtime as members of a union:
  type Text is opaque, and its values are those of String
element and Opaques.Unset cannot be told apart at runtime as members of a union:
  element is abstract, and could be instantiated to a type with values of Opaques.Unset
Opaques.Unset and Opaques.Unset cannot be told apart at runtime as members of a union:
  Opaques.Unset is a member of the union already, and the two collapse into one
```

`Distinct.scala` compiles without a warning: its unions are of different
classes or of literals, or have a bound which keeps the members apart, or are
marked `@unchecked`, or are of a type parameter and a class which no caller
can name.

`Marked.scala` has a method marked `@scala.annotation.internal.distinct`, whose
union is accepted in its generic signature and checked where it is called:

```
scalac -Zdistinct-unions -d out Marked.scala       # one warning, at the second call
```

Without `-Zdistinct-unions`, as on an unpatched compiler, all three compile
silently (upstream has no `@distinct`, so `test.sh` gives it a stand-in). (`erased`'s match is the only place upstream could have said
anything, and it says nothing there either: `List[?]` is a checkable test. It
is the programmer who cannot write the test they wanted.)
