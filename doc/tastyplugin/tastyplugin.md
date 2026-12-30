# Give the TASTy compiler's plan a place for the phases a class read from TASTy does not go through

Lets a class be compiled from its TASTy (`-from-tasty`) with a compiler plugin in the settings, the Scala Native plugin among them, where the compiler failed before it compiled anything.

Always on: it only turns a run which failed into one which succeeds.

## Context

A compiler given `-from-tasty` takes `.tasty` files in place of sources. Its
compiler, `TASTYCompiler`, is the ordinary one with a different beginning: a
class's TASTy holds its typed tree, so in place of the parser, the typer and the
phases which follow them there is one phase, `readTasty`, which reads each class
back. From there on the plan is the usual one: pickling, the transformations,
and the back end.

It is how a class which was compiled for one platform is compiled for another
without its source. The platform is in the settings: `-scalajs` makes the back
end write `.sjsir`, and the same command works for any class whose TASTy is at
hand.

A compiler plugin adds phases to a plan, and says where each goes by naming
phases it must run after and before:

```scala
class PrepNativeInterop extends PluginPhase:
  override val runsAfter = Set(transform.PostTyper.name)
  override val runsBefore = Set(transform.Pickler.name)
```

Nearly every plugin is ordered this way, against `typer`, `posttyper` or
`pickler`, since that is where a plugin first has a typed tree to work on.

## The problem

`Plugins.schedule` looks up, by name, each phase a plugin's phase is ordered
against. `TASTYCompiler`'s plan has `pickler`, and has no phase called `typer`
or `posttyper`, and the lookup fails:

```
java.util.NoSuchElementException: key not found: posttyper
    at dotty.tools.dotc.plugins.Plugins$.schedule(Plugins.scala:186)
    at dotty.tools.dotc.plugins.Plugins.addPluginPhases(Plugins.scala:127)
    at dotty.tools.dotc.Run.compileUnits(Run.scala:494)
    at dotty.tools.dotc.fromtasty.TASTYRun.compile(TASTYRun.scala:13)
```

So no class could be compiled from TASTy with such a plugin. Scala.js's phases
are the compiler's own, and `-scalajs` was accepted; Scala Native's are a
plugin's, and were refused.

[`stagingplugin`](../stagingplugin/stagingplugin.md) is the same fault, in the
other compiler whose plan leaves the frontend out, and has the same remedy.

## How to reproduce it

[`repro/`](repro/README.md) has a plugin of one phase, ordered after
`posttyper`, and a class:

```
scalac -d classes Thing.scala
scalac -from-tasty -Xplugin:marker.jar -d out -classpath classes classes/pkg/Thing.tasty
```

## The solution

`TASTYCompiler`'s plan keeps a place for each of the two phases, where they are
in the standard plan, at which nothing runs:

```scala
override protected def frontendPhases: List[List[Phase]] =
  List(new ReadTasty) ::
  List(new TASTYCompiler.Passed(TyperPhase.name)) ::
  List(new TASTYCompiler.Passed(PostTyper.name)) ::
  Nil
```

`Passed` is a phase with a name and no work: it is never runnable, and returns
its units as it was given them. The class has been through the phase it stands
for, when its source was compiled.

A plugin's phase is then scheduled as it is in an ordinary compilation, and
lands after the class is read, so it is given the class's tree. With the Scala
Native plugin, its three phases take their usual places (`PrepNativeInterop`
between `posttyper` and `pickler`, the others against phases the plan always
had), and the class is written as NIR beside its class file.

Nothing which finds a phase by its class (`ctx.base.typerPhase`,
`postTyperPhase`) is affected: a `Passed` is not of those classes, and they find
no phase in this plan, as before. Nor are the compilers which extend
`TASTYCompiler` with a frontend of their own, the decompiler and the two TASTy
inspectors. A plugin whose phase is ordered against the parser still cannot be
scheduled; it expects a tree which has not been typed, and a class read from
TASTy has no such tree.

## Relevance to Soundness

Soundness's `superlunary` stages quoted code and runs it on another platform. A
quote may name definitions of the module it is written in, which the other
platform's linker then finds missing; `superlunary` compiles them from the TASTy
the JVM compiler left. For Scala.js that worked as it stood. For Scala Native it
carried a compiler of its own, with a phase called `posttyper` which did
nothing, and that can now go.
