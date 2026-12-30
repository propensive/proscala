# Parse `T^{}`, `T^{a, b}` and `A with B` without the compiler's definitions, and say which sources could not be outlined

Keeps a source with `T^{}`, `T^{a, b}` or `A with B` in a signature on the logical source path, where it was left out without a word and every class of it was then "not found"; and has the provider of that path say which sources it had to leave out, and why.

Always on: it turns sources which were lost into sources which are found, and the warning is of a loss which happened silently before.

## Context

A language server types one file at a time, and the file names classes of the
project's other sources. Under `-Ylogical-package-loading` the compiler finds
those on a *logical source path*: before anything is typed,
`LogicalPackagesProvider` reads every source on `-sourcepath` and notes which
packages there are and which source defines something in each. A source is then
read properly when one of its classes is first asked for. The presentation
compiler's `CachingDriver` works this way.

To learn what a source defines, the provider parses it with the outline parser,
which is the ordinary parser except that it skips the bodies of definitions.

The provider's package is part of the compiler's class path, so it is made
while the compiler's context is being set up, before the compiler's
*definitions*, the symbols of `Any`, `Nothing`, `scala` and the rest, are ready:
`ContextBase.initialize()` makes the platform, which asks for the package, and
initializes the definitions last. On the 3.9 line the provider parses in a
context of its own, whose definitions are never initialized.

## The problem

A parser turns text into untyped trees, and has no need of symbols. But three
helpers the parser calls asked the definitions for one:

```scala
ref(defn.NothingType)                                         // makeRetainsAnnot: T^{}
AppliedTypeTree(ref(defn.orType.typeRef), left :: right :: Nil)   // makeOrType: T^{a, b}
AppliedTypeTree(ref(defn.andType.typeRef), left :: right :: Nil)  // makeAndType: A with B
```

An empty capture set is written as `Nothing`, a set of several references as
their union, and `A with B` as an intersection. In the provider's context each
throws a `NullPointerException` from inside `Definitions`.

And the provider caught every exception, under the comment "Silently ignore
parsing errors". So a source with any of those in a signature was left out of
the package and nothing was said. The file being typed then had `Not found:
type …`, or `type … is not a member of …`, for every class of that source, and
nothing connected the error with its cause. A project with capture checking
meets `T^{}` soon enough.

## How to reproduce it

[`repro/`](repro/README.md) has a source for each of the three forms on a
logical source path, and a file which names a class of each, typed by an
`InteractiveDriver`.

## The solution

The helpers name what they mean, and leave finding it to the typer:

```scala
scalaDot(tpnme.Nothing)
AppliedTypeTree(scalaDot(tpnme.OR), left :: right :: Nil)
AppliedTypeTree(scalaDot(tpnme.AND), left :: right :: Nil)
```

`scalaDot(name)` is the tree `_root_.scala.<name>`, which nothing in a source
can shadow, and which the parser's other helpers already use
(`scalaAnnotationDot` for the annotation these same lines build). The typer
resolves each to the symbol the definitions would have given, so what is typed
is what was typed before; upstream's capture-checking, positive, negative and
Java tests give the same diagnostics with the change as without it.

The provider no longer ignores what it catches. It keeps each failure,

```scala
def failures: List[LogicalPackagesProvider.Failure]   // a source, and what its parser threw
```

and, when it has made its package, gives one warning which names them all:

```
Sources which could not be outlined are left out of the source path, and nothing they define will be found:
  src/lib/Legacy.java: java.lang.NullPointerException: …
```

The warning goes to the reporter of the context the driver is set up in, which
is the console's unless whoever makes the driver gives another.

## What the warning shows

It shows the next case at once: **no Java source can be outlined** before the
definitions are ready. The Java parser asks the definitions for the type of
every `int`, `void` and `Object` it meets (`TypeTree(defn.IntType)`), and for
the constructor it gives each class, so every Java source on a logical source
path is left out, as it was before the patch. That is not mended here: those
are types with no name the parser could write in their place
(`FromJavaObject`), and it needs another remedy. With the patch it is at least
said, once, each time a driver is made.

## Relevance to Soundness

Soundness is capture checked throughout, and the first source this lost was one
of its own: `exegesis.LspSession.scala`, whose constructor takes `handlers:
Lsp.Registry^{}`. Fever makes its package from texts it already holds, in a
context which is ready, and was not affected. Anything which edits Soundness
through the presentation compiler was.
