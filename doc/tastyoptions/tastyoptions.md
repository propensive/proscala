# Record the options a recompilation needs in TASTy, and apply them from it

Makes a recompilation with `-from-tasty` generate the code of the original compilation without being given the original's options again: `-Zrecorded-options` writes them into the TASTy, and a run from TASTy takes them from the files it reads.

## Context

A unit can be compiled again from its TASTy, with `-from-tasty`, and the phases
after the pickler then run as they did the first time. Some of them consult the
compiler's options. Under `-Yexplicit-nulls`, a call of `toString` on a value
which may be `null` becomes `Objects.toString(value)` (on recent upstreams); the check that an
`@experimental` definition is used only in experimental mode is made after the
pickler, and goes by `-experimental`; the inliner stops at `-Xmax-inlines`.

So a recompilation gives the original's code only if those options are given
again, and nothing in the file says which they were. Each tool that recompiles
TASTy has had to carry its own list. Recompiling fifteen Soundness modules with
each of the build's fifty options left out in turn found three which matter to
the code (`-Yexplicit-nulls`, `-Yno-flexible-types`, `-experimental`) and one to
the debug information (`-Zinline-source-maps`), in one build, on the JVM.

## Reproduction

[`repro/`](repro/):

```scala
package app

import scala.annotation.experimental

@experimental def preview: String = "preview"

object Show:
  def main(args: Array[String]): Unit = println(preview)
```

```
scalac -Zrecorded-options -experimental -d a Show.scala
scalac -from-tasty -d b -classpath a a/app/Show.tasty 'a/app/Show$package.tasty'
```

Without the flag, the second command fails: `Experimental definition may only
be used under experimental mode`. [`repro-nulls/`](repro-nulls/) is a program
which prints `null` compiled from source and throws recompiled by stock Scala,
and [`repro-mixed/`](repro-mixed/) recompiles two files which disagree.

## Solution

**Recording.** Under `-Zrecorded-options` the pickler adds a section to each
TASTy file (`core/tasty/RecordedOptions.scala`):

    Section "ProscalaOptions": Utf8Ref*

Each entry is an option as it is written on the command line, for each of these
whose value is not its default:

| Options | Read by |
| --- | --- |
| `-Yno-flexible-types`, `-Yflexify-tasty` | the types of Java members, and so the pattern matcher |
| `-experimental` | the check of experimental definitions |
| `-Xmax-inlines`, `-Xmax-inlined-trees` | the inliner |
| `-Ycheck-all-patmat`, `-Yno-patmat-opt` | the pattern matcher |
| `-Ylegacy-lazy-vals` | `LazyVals` |
| `-Xmixin-force-forwarders`, `-Xno-forwarders`, `-Xno-generic-signatures` | `Mixin` and the backend |
| `-Zbare-equality`, `-Zdeterministic`, `-Zinline-source-maps` | the inliner and the backend |

The list was made by reading which settings the phases after the pickler
consult, and keeping those which say *how* a source is compiled. Options which
say what it is compiled *for*, or where, are left to the recompilation: the
platform (`-scalajs`), the Java version (`-release`), the bytecode optimizer
(`-opt`), and every path (`-sourceroot`, `-d`, `-coverage-out`). A file compiled
with the flag always has the section, even if empty: it then says that each
option had its default, where a file without the section says nothing.

`scalac -print-tasty` shows the section:

    Options (2 bytes, starting from 497):
      2 [-Yno-flexible-types]
      3 [-experimental]

**Applying.** `Driver.fromTastySetup`, which already reads the files to find
their classpath, now also sets the run's options from them, before the run and
its definitions exist:

```scala
ctx1.setSettings(core.tasty.RecordedOptions.applyTo(files.filter(_.exists)))
```

This half needs no flag. Explicit nulls is taken from the attribute upstream
writes (`EXPLICITNULLSattr`), so it is restored for any TASTy file, stock
Scala's too; the other options are taken from the section.

An option given on the command line is never taken from the files, so
`-Yexplicit-nulls:false` still recompiles without it. These are settings of the
run, not of a unit, so where the files of one run disagree there is no value
that suits them all, and the run stops, naming the option and a file for each
value. Two kinds of option only allow more, and a unit compiled without them
generates the same code with them: for `-experimental` and the inlining limits
the run takes the most permissive value instead.

## Compatibility

The section is not one of upstream's. A TASTy reader looks sections up by name
(`TastyUnpickler.unpickle`), and never visits one it does not ask for, so stock
Scala reads a file with the section as it reads one without: stock 3.9.0
compiles against such a file, recompiles it with `-from-tasty` and prints it.
The attributes section was not used, because upstream's reader fails on an
attribute tag it does not know, and a tag chosen now could be given another
meaning upstream later.

Without `-Zrecorded-options` no section is written, and TASTy is byte for byte
what it was.

## Not covered

`-Wunused:imports` moves a line number by one in a few recompiled units, which
is a defect of its own. Language features enabled by `-language:` rather than
by an import made no difference to any measured module, and are not recorded;
capture checking and pure functions are attributes already.
