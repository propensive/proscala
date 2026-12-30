# Empty the compiler's map of magic headers between runs

Stops a compiler which is kept between runs, as a language server's is, from holding every source it has ever given a position in.

Always on: it changes nothing a compilation produces, only what the compiler keeps afterwards.

## Context

A compiler can be used for many runs. A language server keeps one for as long as
a project is open, and types a file again each time its text changes: the
compiler's `InteractiveDriver` makes a new `SourceFile` of each version and
starts a new run on it.

What a compiler knows that outlasts a run is held in its `ContextBase`: the
symbols it has loaded, the types it has made, the sources it has read.
`Compiler.newRun` calls `ContextBase.reset()` before every run but the first,
which empties what must not outlast one, the maps of sources and files among
them:

```scala
def reset(): Unit =
  uniques.clear()
  ...
  sources.clear()
  files.clear()
```

Upstream #25706 added the option `-Ymagic-offset-header`, for sources which are
generated from others: a line of a source may say which file it was made from,
and at what offset, and positions are then reported in that file. Whether a
source has such a line is looked for once, and remembered in a map beside those
two:

```scala
private[dotc] val magicHeaderCache: mutable.Map[SourceFile, WrappedSourceFile.MagicHeaderInfo] =
  mutable.Map.empty
```

## The problem

`reset()` does not empty that map, and nothing else does.

A source is added to it the first time a position in it is asked for, which is
when anything is reported there and whenever a tree's or a symbol's position is
read: `Positioned.sourcePos`, `Symbol.sourcePos` and `SrcPos.sourcePos` all go
through it. It is added whether or not the option is given. Without the option
what is remembered is that the source has no header.

So a driver which has typed fifty versions of a file holds fifty `SourceFile`s
as the map's keys, each with its text, for as long as it lives. Closing the file
returns nothing.

On its own this is not large, the text of each version. It matters because the
sources are held at all: propensive/proscala issue 173 describes how a kept
driver also holds the symbols and trees of every version, and this map is one
of the things which would still hold each version's source once that is mended.

## How to reproduce it

[`repro/`](repro/README.md) types one file fifty times with an
`InteractiveDriver`, a comment changed at its end each time, and counts the
map's entries after the second run and after the fiftieth. Without the patch
there are two, and then fifty.

## The solution

`reset()` empties the map with the others:

```scala
sources.clear()
files.clear()
magicHeaderCache.clear()
```

Nothing is lost by it. An entry is a pure function of the source's text and the
option, and is made again when it is next asked for; with the option not given,
making it costs nothing. During a run the map is as it was, so a source is still
looked at once in each run.

After a run the map holds the sources of that run, as `sources` does. A driver's
map is therefore no larger after fifty runs of a file than after two.

## Relevance to Soundness

Fever, the language server for Soundness, keeps one `InteractiveDriver` for each
workspace and types a file at each pause in its editing. It reckons what each
run leaves behind and replaces the driver when that passes a limit; the less a
run leaves, the less often that is paid for.
