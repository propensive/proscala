# Deterministic output

Under `-Zdeterministic`, what a compilation writes depends on its sources, options and classpath alone: not on the order the sources are given in, the directory the compiler runs in, or what else the JVM is compiling.

Enabled by `-Zdeterministic` ([zflags](../zflags/zflags.md)); without it, upstream's code runs at every site this patch touches.

## Context

Mill, sbt and every Zinc server keep one JVM and compile many modules in it,
several at once; they run the compiler in a directory of their own choosing; and
they pass the sources in whatever order a directory walk gave. Each of these
changes the output, and so two builds of one commit of [Soundness](https://soundness.dev) differed in about sixty TASTy files.
Five things were behind it.

**Identity hashes.** A `Name` is interned, and its `hashCode` is its identity; a
`Type`'s hash is made from those, and from `getClass.hashCode`. The name table
belongs to the JVM, so the hash of a name depends on which thread first made it,
and on how many objects that thread had hashed before. This is harmless until a
hash-ordered collection is iterated into a tree, which the compiler did for the
forwarders of a wildcard `export` (a `Set[Name]` of member names), and for the
members of the class which ties a recursive knot of by-name givens (a
`mutable.Map[Type, …]`).

**The working directory.** A source path read from TASTy is relative to the
source root of the compilation which wrote it. When a tree with such a position
was pickled again — the expansion of a transparent inline method from a library —
the path was resolved against the *working directory* and then made relative to
`-sourceroot`, so that a compiler running in `out/` wrote
`out/library/src/scala/compiletime/package.scala`. Mill's sandbox directory has a
random part: the path, and with it the TASTy's UUID, changed with every build.

**The order of the sources.** Symbols are numbered as they are made, in the order
of the compilation units, and a `Symbol`'s hash is its number. A macro which
folds over a `Set[Symbol]` therefore emits its code in an order which follows the
order of the source arguments.

**Jars.** With `-d classes.jar`, entries are written as the backend's threads
finish them, each with the current time.

**The garbage collector.** Types are hash-consed in tables which hold them
weakly, and which are emptied when units suspended for a macro are resumed in a
second run. A class which both runs mention then has two references, equal but
not the same, and which of them a later type holds depends on when a collection
last ran. TASTy shares a type it has already written only if it is the same
object, so the bytes differed. Nothing else needs to be running for this: one
compilation, alone in its JVM, gave four results in four runs.

## How to reproduce it

Four of the causes have a reproduction, with a `test.sh` which shows upstream's
behaviour without the flag:

- [`repro/`](repro/README.md) compiles `export Verona.*` in a JVM which is
  compiling other sources on other threads, six times: without the flag the
  forwarders come out in a different order each time (since upstream #27767,
  in the order of their names, which the flag replaces with the order of their
  declarations);
- [`repro-order/`](repro-order/README.md) compiles four sources, one a macro
  over a `Set[Symbol]`, forwards and backwards;
- [`repro-cwd/`](repro-cwd/README.md) compiles a use of `summonInline` in two
  directories;
- [`repro-jar/`](repro-jar/README.md) writes the same classes to a jar twice.

The fifth has none which is small: it was found, and its repair checked, in
Soundness's `gesticulate` module, compiled with a heap of 700MB.

## The solution

The hashes are left alone: a name's identity hash is on the hottest path of the
compiler. Instead the output is made independent of them, at the few places
where their order reaches it.

`Type.memberDenots`, through which every list of a type's members is made
(`membersBasedOnFlags`, `implicitMembers`, …), takes the names in their own order:

```scala
if config.Proscala.enabled(config.Proscala.Deterministic) then
  for name <- memberNames(keepOnly).toSeq.sorted do f(name, buf)
else
  for (name <- memberNames(keepOnly)) f(name, buf)
```

A wildcard export puts the members its path's class declares first, in the
order of their declarations; the inherited ones follow by name. The implicit dictionary, and the maps from which `Namer`
enters companions, become `LinkedHashMap`s.

A source made from a path read from TASTy is marked, and
`SourceFile.pathRelativeToSourceRoot` gives such a path back as it was read,
never asking where the compiler is running.

`Run` sorts the compilation units before the first phase, and again when
suspended units are resumed, by their paths relative to the source root, compared
by code unit (`String.compareTo`), so the order is one which every machine agrees
on. A jar's entries are kept until the
jar is closed, then written in the order of their names, the manifest first, all
with one time: that of `SOURCE_DATE_EPOCH` if it is set, the start of 2010
otherwise.

The pickler finds a hash-consed type it has written before by equality, not only
by identity, and writes a reference to the first. That is the reference it would
have written for the same object, so the format is unchanged, and upstream reads
the result as it reads any TASTy.

## Using it

Pass `-sourceroot` as well, naming the root of the checkout: it defaults to the
working directory, and a path outside it is written in full. The diagnostics
come in the order of the units, so their order changes too.

One hazard is left to authors of macros. `TypeRepr` *is* the compiler's `Type`,
so a `Set[TypeRepr]` or a `Map[TypeRepr, …]` is ordered by identity hashes, and a
macro which iterates one into its expansion is not deterministic in a JVM which
has compiled anything else. Sort before emitting — by `show`, say — or keep a
`List`.
