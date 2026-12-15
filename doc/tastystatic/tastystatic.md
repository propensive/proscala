# Accept a static field's initialization in a unit recompiled from TASTy for Scala.js

Lets `-scalajs -from-tasty` compile a unit which defines an enum with value cases, or any other static field, which the Scala.js backend refused with "Assignment to static member … not supported".

Always on: it only turns a compilation which failed into one which succeeds.

## Context

Scala.js has no equivalent of assigning to a static field of a Java class, so
its backend refuses such an assignment. Scala's own static fields are another
matter: the value cases of an `enum`, and members annotated `@static`, are
static fields of the class, and are assigned in its static initializer. The
backend tells the two apart by where the field is defined:

```scala
case Assign(lhs0, rhs) =>
  val sym = lhs0.symbol
  if (sym.is(JavaStaticTerm) && sym.source != ctx.compilationUnit.source)
    throw new FatalError(s"Assignment to static member ${sym.fullName} not supported")
```

A static field whose source file is the one being compiled is one this
compilation defines, and its assignment is let through.

That test assumes a unit compiled from source. A unit read from TASTy (by
`-from-tasty`, or by a tool built on `TASTYCompiler`) has the `.tasty` file as
its `source`, while its symbols name the `.scala` file they were written in,
which TASTy records. No symbol's source is a TASTy file, so the test fails for
every static field, including those the unit itself defines.

## How to reproduce it

An ordinary enum ([repro/](repro/)):

```scala
package app

enum Reason(val number: Int):
  case OutOfRange extends Reason(1)
  case Unknown extends Reason(2)
```

```
scalac -scalajs -d a Reason.scala
scalac -scalajs -from-tasty -classpath a -d b a/app/Reason.tasty
```

The first command succeeds. The second fails:

```
Assignment to static member app.Reason$.OutOfRange not supported
```

The error is a `FatalError` with no position, and it ends the backend, so no
later unit of the run gets its `.sjsir` file either. On the JVM the same
recompilation works: only the Scala.js backend makes this test.

It was found in [Soundness](https://soundness.dev), whose Abscission shaker
reads the units of a program from TASTy and compiles those it keeps for
Scala.js. `jacinta.Json.Error.Reason` is an enum of this shape, and stopped
every run which reached it.

## The solution

The test is kept, and made against the source the unit's trees were written
in. That is the source of the unit's tree: for a unit compiled from source it
is the unit's own source, and for one read from TASTy it is the `.scala` file
the trees were unpickled into, the same one the unit's symbols have.

```scala
val unitSource = {
  val unit = ctx.compilationUnit
  if (unit.tpdTree.source.exists) unit.tpdTree.source else unit.source
}
if (sym.is(JavaStaticTerm) && sym.source != unitSource)
  throw new FatalError(s"Assignment to static member ${sym.fullName} not supported")
```

So a unit read from TASTy is put to the same test as one compiled from source:
an assignment to a static field defined in the same source file is accepted,
and one to a static field of a Java class, or of a class in another file, is
refused as before.

Nothing changes for a compilation from source, where the two sources are the
same object, and nothing changes on the JVM.
