# Give the staging compiler's plan a place for the phases a quote does not go through

Lets a quote be staged (`scala.quoted.staging.run`) with a compiler plugin in its settings, the Scala Native plugin among them, where the staging compiler failed before it compiled anything.

Always on: it only turns a run which failed into one which succeeds.

## Context

`scala.quoted.staging` compiles a quote at run time. Its compiler,
`QuoteCompiler`, is the ordinary one with a different beginning. A quote is
typed already, and is held pickled, so in place of the parser, the typer and
the phases which follow them there is one phase, `quotedFrontend`, which
unpickles the quote into the body of a method of a class; and of the phases
around pickling only those which deal with inlining and nested quotes are
kept. From there on the plan is the usual one: the transformations, and the
back end.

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
against. `QuoteCompiler`'s plan has no phase called `typer`, `posttyper` or
`pickler`, and the lookup fails:

```
java.util.NoSuchElementException: key not found: posttyper
```

So a quote could not be staged with any such plugin in the compiler's settings.
The settings are how a quote is compiled for another platform: `-scalajs`
works, and writes `.sjsir` beside the class file, because Scala.js's phases are
the compiler's own. Scala Native's are a plugin's, and were refused.

## How to reproduce it

[`repro/`](repro/README.md) has a plugin of one phase, and this:

```scala
given Compiler =
  Compiler.make(getClass.getClassLoader.nn)
    ( using Compiler.Settings.make(Some(out), List("-Xplugin:marker.jar", "-classpath", library)) )

val reverse: String => String = run('{ (text: String) => text.reverse })
```

## The solution

`QuoteCompiler`'s plan keeps a place for each of the three phases, where they
are in the standard plan, at which nothing runs:

```scala
override protected def frontendPhases: List[List[Phase]] =
  List(new QuotedFrontend) ::
  List(new Passed(TyperPhase.name)) ::
  List(new Passed(PostTyper.name)) ::
  Nil

override protected def picklerPhases: List[List[Phase]] =
  List(new Passed(Pickler.name)) ::
  List(new Inlining) ::
  ...
```

`Passed` is a phase with a name and no work: it is never runnable, and returns
its units as it was given them. The quote has been through the phase it stands
for, when the code around the quote was compiled.

A plugin's phase is then scheduled as it is in an ordinary compilation, and
lands after the frontend, so it is given the class which holds the quote. With
the Scala Native plugin, its three phases take their usual places
(`PrepNativeInterop` between `posttyper` and `pickler`, the others against
phases the plan always had), and the staged class is written as NIR too.

Nothing which finds a phase by its class (`ctx.base.typerPhase`,
`postTyperPhase`, `picklerPhase`) is affected: a `Passed` is not of those
classes, and they find no phase in this plan, as before. A plugin whose phase is
ordered against the parser still cannot be scheduled; it expects a tree which
has not been typed, and a quote has no such tree.

## Relevance to Soundness

Soundness's `superlunary` stages quoted code and runs it elsewhere: in another
JVM, and now on Node, on a WebAssembly runtime and as a native executable, so
that one benchmark can be measured across platforms. Scala.js and WebAssembly
needed nothing from the compiler. Scala Native was blocked on this.
