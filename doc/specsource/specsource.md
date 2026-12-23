# Place a generated specialization in the file of the trait it specializes

Makes the classes generated for a specialization of a specialized trait the same bytes whichever file, in whichever module, first asked for them, by building them as classes of the trait's own source file.

Always on. It changes what a run records about where a generated class comes from — its `SourceFile` attribute, its line numbers, the positions in its TASTy — and nothing about how the class behaves.

## Context

A *specialized inline trait* is compiled once for each combination of
primitive type arguments it is used at:

```scala
inline trait Cell[K: Specialized, V: Specialized]:
  def first(key: K, value: V): K = key
```

Using `Cell[Char, Float]` makes the compiler generate an interface trait,
`Cell$$sp$scala$Char$scala$Float`, and instantiating it an implementation
class, `Cell$impl$scala$Char$scala$Float`, both in the trait's package. A run
which finds them on the classpath uses them (see
[specreuse](../specreuse/specreuse.md)); otherwise the first compilation unit
to need them generates them, wherever the trait itself was compiled.

## The problem

The generated classes were given the position of the expression which asked
for them, in the unit which held it. With this in one module

```scala
object A:
  val cell: Any = new Cell[Char, Float] {}
```

and the same expression on another line of `b.scala` in a second module which
does not see the first, each module emitted the two classes and their TASTy,
and no file of the four was the same in both. One said it was compiled from
`a.scala` and the other from `b.scala`; their line numbers were those of the
two `new` expressions; their TASTy named the two files, held the lengths of
their lines, and carried their imports. Two jars then shipped one class name
with different bytes, and what a build produced depended on which file
happened to use a specialization first.

The classes were not consistently placed even so. Their symbols were given the
trait's file, so an error reported on one of them — a clash of two methods
after erasure, say — named the library's file at an offset taken from the
user's.

## Reproduction

[repro/](repro/README.md) compiles a library and two modules which each
generate `Cell[Char, Float]`, and compares what they emit.

## The solution

`SpecializeInlineTraits` (`DesugarSpecializedTraits` before upstream #27612)
now builds the generated classes in the trait's file, at the span of the
trait's definition:

```scala
private def placeOf(spec: Specialization)(using Context): (SourceFile, Span) =
  val source = spec.symbol.source
  if !source.exists then (ctx.source, spec.span)
  else
    val body = if Inlines.hasBodyToInline(spec.symbol) then Inlines.bodyToInline(spec.symbol) else EmptyTree
    val span = if body.source == source then body.span else NoSpan
    (source, if span.exists then span else Span(0))
```

The members a generated class is given are the trait's, inlined, and already
have the positions they have in the trait's file; they now keep them, so a
stack trace through `first` names the line it is written on.

A generated class stays in the compilation unit which asked for it — that is
the unit a build tool recompiles to get it again — so everything which took
the unit's file for the class's now asks for the class's file,
`CompilationUnit.specializationSource`:

- the pickler: the source attribute and the line sizes of the TASTy are the
  trait file's, the package clauses around the class are placed there, and the
  unit's imports are left out;
- erasure, which moves code inlined from another file to its call site, and
  must not move the trait's own code;
- the JVM backend's `SourceFile` attribute, and under `-Zinline-source-maps`
  its source map, of which each generated class has its own;
- the Scala.js backend, which read every span against the unit's file;
- the check of positions under `-Ycheck`.

A trait is as often read from TASTy as compiled, and three details make the
result the same either way. The symbol of a class loaded from the classpath has
no span, so the unpickler gives the trait's body the span of its definition,
looked up in the TASTy. The file of such a trait is known by its path and its
line sizes alone, so the sizes are written from what was read, not from a file
of that name which may or may not be on disk. And in Scala.js IR its path
stays relative, where it was resolved against the working directory.

### Errors

An error in a generated class is still reported where the user can act on it.
The position which first asked for each generated class is recorded, and an
error raised in the class, or while it is generated, is reported there, with
the trait beneath it in the error's inline stack:

```
-- [E120] Naming Error: use.scala:4:33 ----------------------------
4 |  val c: Any = new Clash[Char] {}
  |                                 ^
  |Conflicting definitions: ...
  |Inline stack trace
  |This location contains code that was inlined from clash.scala:5
```

## What it does not do

Two modules agree on a specialization they both generate; a jar check which
refuses the same class in two jars still refuses it. A library avoids that for
the specializations it expects by using them itself, so that later modules
find them on the classpath.

Classes generated from a trait compiled in the same run and from the same
trait read from TASTy have the same positions, but their TASTy can still differ
in how types are shared, as that of any code compiled against source and
against TASTy can. Scala.js IR records an absolute path for a file which is
being compiled, as it does for every class.

## Relevance to Soundness

Soundness publishes specialized tables and cells in one module and
instantiates them in many. Which specializations a user's module ends up
generating is not something the library can foresee, and reproducible
artefacts require that the answer not depend on which of the user's files came
first.
