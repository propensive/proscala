# AGENTS.md

This file documents how the Proscala repository is organised — its layout,
patch rules, tooling and release process.

Everything lives on one branch, `main`. The Scala source is not stored here: a
source tree is generated from any upstream `scala/scala3` commit plus this
repository's patches, into a worktree under `worktrees/`. That tree is pure
upstream source plus the patches, so it carries *upstream Scala 3's* own
`AGENTS.md` — a different, unrelated file about building `dotc` with sbt, which
knows nothing of patches or this fork's layout. If you are working in a
generated tree, the `AGENTS.md` next to you is not this one: read this file from
`main`.

**Important**: all AI-assisted contributions, including code, PR/issue descriptions, comments, and code reviews, must comply with the [LLM usage policy](LLM_POLICY.md) — state LLM usage clearly in descriptions, commit messages, etc.

## Project Overview

Proscala is the Propensive fork of the Scala 3 compiler (`dotc`), standard
library and language spec. It maintains a small set of patches on top of
upstream `scala/scala3`. We care about maintainability. "The tests pass" is not
enough to justify that a change is good.

The patches can be applied to **any** `scala/scala3` commit from the 3.9 era on —
a release, a release candidate, a nightly, the head of a branch. The patches are
kept in a [Jiku](https://github.com/propensive/jiku) store, which holds what
each patch does **at each upstream commit where that differs**, and carries it onto
every later commit; each patch also records **where it applies**. So the tools
derive, for any target, the right patches as they should be there, mechanically.
That makes it
possible to build the fork on the exact upstream a bug report names, to bisect
upstream for the commit that makes a patch unnecessary, and to try a nightly
before moving a release line onto it.

Proscala has **its own version number**, independent of the Scala it patches
(see *Proscala version numbers*), and each release is published for every Scala
release from 3.9.0 on and for a snapshot of every upstream branch developing an
unreleased version (`main`, `lts-3.9`, `release-3.10.1`, …).

`main` holds the patches, the documentation, the repository-wide files **and the
build** (the Makefile, per-stream config, vendored Scala.js sources and helper
scripts). Nothing is ever force-pushed: a new or changed patch, a new upstream to
support and a release are each an ordinary commit (or tag) on `main`.

## Repository layout

- **`.jiku/`** — the patches, as a Jiku store (below): what each patch
  does at each `scala/scala3` commit, and **the one order patches are applied
  in**, everywhere. The first is always `zflags`, the stream base (below).
- **`patches/<patch>/message`** — the patch's author, date and commit message.
- **`patches/<patch>/meta`** — where the patch applies, if not everywhere (below).
- **`mk/<stream>.mk`** — a **stream**: a named upstream commit we develop
  against, with its hand-tested build config. `UPSTREAM_SHA` is the `scala/scala3` commit
  and `UPSTREAM_REF` the branch it is taken from.
  The streams are `3.9` (on `lts-3.9`) and `3.10` (on `main`). A stream carries
  no patch list of its own: it carries whatever the patches' bounds say applies
  at its commit.
- **`worktrees/<target>`** — git-ignored; generated source trees, made by
  `bin/proscala-tree`. Each is a git worktree of this repository, with one commit
  per patch on top of an upstream commit. (`worktrees/.jiku` is the store's
  own working tree, which Jiku requires and the tools do not use.)
- **`doc/`** — per-patch documentation (below); **`bin/`** — the tooling;
  **`mk/scalajs-ir/`**, **`library-js-aux/`**,
  **`project/ScalaLibraryFilesToCopy.scala`** — build inputs overlaid into a tree.
- **`rep/`** — reproductions of the capture-checking and separation-checking failures
  Soundness has met, with the scripts which run them against the compiler Soundness pins
  (`rep/README.md`). They need a Soundness checkout, and nothing else here depends on them.

Which patches apply to a target is decided by **ancestry** between upstream
commits, so the tools need upstream history: from `PROSCALA_SINCE` (2026-05-01,
set in `bin/proscala-lib.sh`) on, the supported window, inside which every commit
of the store and every bound must lie. They fetch what is missing on demand, from a remote named
`upstream` if you have one, else straight from GitHub. This repository holds
none of that history itself: a full clone fetches upstream's whole history the
first time it is needed (as the workflows, which check out full history, do),
and an `upstream` remote you already have saves that. In a shallow clone the tools fetch `PROSCALA_DEPTH`
(5000) commits behind each upstream commit they need, and **refuse** to choose
patches if that history stops short of the window, rather than silently
answering ancestry questions wrongly. Work in progress may be pushed to any
branch for safe keeping, but nothing depends on such branches.

The repository used to hold each patch as a branch per stream
(`feature/<stream>/<patch>`, merged into `trunk/<stream>`, published through
`release/<stream>`), then as one file per stream, and then as `git format-patch`
files, one for each version of a patch that upstream's changes had made necessary
(`patches/<patch>/<anchor>.patch`, chosen between by `patches/series` and each
patch's `meta`). The branches were retired in October 2026, and the repository
was recreated from `main` alone, without the `scala/scala3` fork history it had
carried until then; the patch files gave way to the store in November 2026.

### The store

`.jiku/` is a [Jiku](https://github.com/propensive/jiku) store: a store
for documents which exist in many versions along independent axes, each version
kept as the lines by which it differs from the one it derives from. Ours has two
axes (`.jiku/config.tel`):

- **`patch`** — a chain: `none`, then every patch, each the child of the one
  before it. The chain is the order the patches are applied in.
- **`upstream`** — *sourced*: its values are `scala/scala3` commits, and the
  content at a commit is that commit's tree, read from this repository's git
  objects. Each value is beneath the nearest earlier commit which is a value.

A document is a source file, by its path. Its content at `(patch, commit)` is the
upstream file at that commit with every patch up to that one applied. What a
patch does there is kept in `.jiku/data/<patch>/<commit>/_/<path>.delta`, as
hunks against the content the patch before it has — or as the whole file, without
the `.delta`, where the patch adds it. A hunk checked in at one commit is carried
onto every commit descended from it: Jiku finds the lines the hunk was written
against in the file as upstream has it there. So **nothing is stored at a commit
where a patch does what it did at the nearest earlier value**, and a patch is
checked in again only where upstream changed the code around it, or the patch
itself changed.

A hunk which no longer finds its lines as they were — upstream changed lines the
patch changes, or sits beside — is **stale**: the patch's own lines are still
used, as a three-way merge would have used them, but a person must look. Checking
the patch in at that commit, as it should be there, makes it fresh from there on.

Things to know about the store:

- **A commit inherits only from its ancestors.** What is checked in on `main`
  after `lts-3.9` forked from it does not reach `lts-3.9`: a patch for both lines
  is checked in on each, or at a commit they share.
- **The stored files are not for reading.** A hunk holds an imprint (a hash) of
  the lines it replaces, not the lines. Review a change to a patch as the diff of
  its commit in a tree (`bin/proscala-tree <target>`, then `git show`), or with
  `jiku cat <path> <patch> <commit>`.
- **Files end with a line feed.** Jiku holds lines, so a file a patch touches
  is written with its last line ended, even where upstream's is not; and the
  tools refuse to export a file whose last line is not.
- **Text only.** A patch cannot change a binary file or a file's mode, and a
  rename is a file removed and a file added.
- **The tools run `jiku` in a scratch copy of the store** (a *view*), in which
  the commits they ask about are values, and write back only what is checked in:
  an export is proved there before the store is touched, and a patch its bounds
  exclude is taken out there without being recorded. So use `bin/proscala-*`, not
  `jiku checkin`, to change the store. Reading it directly is fine, at any
  commit: `jiku cat <path> <patch> <commit>`, `jiku export <dir> <commit>
  --along patch` (every patch at once), `jiku check`. The version of Jiku
  the tools are tested with is in `etc/jiku-version`.
- **The store names its source**: `repository .` under `source` in
  `.jiku/config.tel` says that upstream's commits are read from this
  repository. Without that line `jiku` reads no upstream content, and shows
  only the files which patches add.
- **Jiku runs as a background process**, which the first call starts. Deriving
  every patch at a target takes a few seconds, the first call after it starts
  rather longer, while it reads upstream's history. `jiku todo` has been seen
  not to finish on this store (0.7.0), and to hold up every later call: if the
  tools hang, stop the `jiku` Java process, and the next call starts another.
  The tools give each call `PROSCALA_JIKU_TIMEOUT` seconds (600; `0` for no
  limit), and one which overruns, or fails for a reason of Jiku's own, ends the
  tool with the call it was, the daemon's log, its memory and its threads — an
  error of Jiku's can mislead, as any exception it does not know is reported as
  "not supported by the filesystem".
- **Jiku's background process can run out of memory.** It has a quarter of the
  machine's memory for its heap (4 GB on a GitHub runner), keeps what it has read
  for each view it serves, and one process serves every tool: the release's check,
  run after its targets were worked out, has filled it. Jiku 0.12.1 holds far
  less between commands, and when its heap does fill it says that the background
  process ran out of memory and has been stopped; earlier versions failed saying
  `OutOfMemoryError`, or saying nothing. The tools ask a call which only reads
  (`export`, `cat`, `check`) once more, of a new process, and say that they did.
  `jiku restart` stops the process by hand.
- **Jiku's background process downloads what it runs on**, from Maven Central, the
  first time it starts on a machine, and Central refuses runners which ask for the
  same files at once, as a release's builds do. A call which could start no
  process is asked again, up to five times, after a growing wait. Central can go
  on refusing a runner for longer than that, so the workflows keep the jars
  (`~/.cache/burdock`) in a cache, by the version in `etc/jiku-version`: the
  first job of a run saves them, and the builds which follow restore them.
- **Where upstream deletes a file a patch changes**, the store still holds the
  patch's lines for it at later commits, with nowhere to put them; `jiku status`
  says so there. A patch whose bounds exclude those commits (as `prunecomplete`'s
  do) is unaffected: the tools take it for out of range and never ask.

A patch's **message** — `patches/<patch>/message` — is two header lines, `Author:`
and `Date:`, an empty line, and the commit message, which ends with a trailer
naming the patch,

    Proscala-Patch: aliascap

which is how `bin/proscala-export` maps a tree's commits back to patches.

### Bounds: where a patch applies

A patch applies to every target unless it has a `meta` file which says otherwise,
with lines of three kinds. Each names an upstream commit and applies to that commit and
everything descended from it; a patch may have several of each, one per line of
history (a fix landing on `main` and, separately, as a backport on a release
branch):

| Line | Meaning |
| ---- | ------- |
| `needed-from <sha>`   | only on descendants of `<sha>`: upstream introduced the problem there |
| `obsolete-from <sha>` | not on descendants of `<sha>`: upstream fixed it there |
| `absent-from <sha>`   | not on descendants of `<sha>`: deliberately not carried on that line |

Each line ends with a `#` comment giving the reason. Bounds cannot be worked out
mechanically — a patch failing to apply looks the same whether the code it fixes
does not exist yet, was fixed upstream, or merely changed — so they are written
by hand, from what is known about the problem; where the exact commit is not
known, the comment says so. The store agrees with them at each of its
commits: a patch has nothing checked in outside its range, and at the commits
of the store which an `obsolete-from` or `absent-from` excludes it has the
content of the patch before it checked in, which cancels what it inherits.
(`bin/proscala-check` verifies this. At any other commit the bounds decide: a
patch which is out of range there, yet inherits something, is taken out by the
tools in their view, and `bin/proscala-fill <target>` records that.) For example, `nullreceiver` is `obsolete-from` both
upstream's fix on `main` and its backport to `release-3.10.0`.

### Deriving the patches for a target

For a target commit, the tools derive every patch in the chain, in order, and
give each one of four answers:

| Status | Meaning |
| ------ | ------- |
| `plain`   | the patch is there, every hunk of it finding its lines as they were |
| `stale`   | it is there, but upstream changed lines it changes or sits beside |
| `out`     | its bounds exclude the target; it changes nothing there |
| `missing` | in range, but the store has nothing for it on this line of history |

`bin/proscala-tree` refuses to build a tree with a stale or missing patch unless
told `--allow-stale` or `--allow-missing`, and `bin/proscala-coverage` lists both
as gaps to fill. `bin/proscala-fill` confirms the stale patches whose changes are
unaltered; the rest are put right in a tree and exported.

### Patch rules

- Every patch is a pure-source change on the stream base — just its own change,
  with **no build files** (the build lives on `main` and is overlaid at build
  time). A bare id like `aliascap` means exactly that change.
- **`zflags` is the stream base, not a patch**: it adds the `-Z` setting and the
  registry of names behind which the fork's opt-in behaviours are enabled
  (`config.Proscala`; see `doc/zflags/zflags.md`). It comes first in the series,
  has no row in `doc/README.md`, and is edited only to register a new gated
  patch's name.
- **Gate a patch behind `-Z` only where its off state is a meaningful choice**:
  a change to what the compiler produces for code it already accepted, or one
  that rejects code upstream accepts. A crash, hang or spurious-error fix is
  always on. A gated patch registers its name in `config.Proscala` in `zflags`
  (one edit there, never in the patch) and tests
  `config.Proscala.enabled(config.Proscala.<Feature>)` at each site, keeping
  upstream's code as the other branch; its doc states the flag, and its row in
  `doc/README.md` carries it in the `Flag` column. Flags that change pickled
  capture sets must be documented in `doc/compatibility.md` as shared across
  module boundaries. See `doc/zflags/zflags.md`.
- A patch is a single self-contained change, held as one commit. (Work on it in
  as many commits as you like; squash them before exporting.)
- **Keep patches independent.** Do not make a patch rely on another merely
  because they were developed together. Two patches may touch the same file, in
  which case the later one in the series is written against the earlier one's
  result — that is ordering, not dependency.
- **Genuine dependencies only.** If a patch cannot work — or cannot even make sense —
  without another patch, name it `<dependency>-<patch>`, hyphen-separated, and
  list it after its dependency. Example: `wasm-witcall` — the `witcall` intrinsic
  builds on `wasm`.
- Prefer the shortest name that captures the real dependency. Long chains of many
  patch ids (`a-b-c-d-…`) are a smell — they are almost always an aggregation
  masquerading as a dependency and should be collapsed back to independent patches.

### What the streams carry

The bounds give the streams different patch sets:

    stream 3.9    95 patches   carries blocktypeapply, castbox, depset, keepreader, parenarrow, splicealias, samstateful, staleread, virtualdir
    stream 3.10   126 patches   adds accessorcap, adaptpath, aliaspath, aliasrun, anonascribe, anykindcap, applykind, arraycapset, bindscrutinee, bynamecapset, capsetuse, closureparams, closurerecheck, definefurther, dependbound, exportresult, exportuses, fuelslots, gadtcaptures, implicitparts, inferredmeet, inlinebyname, inlinecomplete, inlinetraitimport, inlinetraittrace, integratemap, javaobject, jsmulticatch, macrosingleton, proxyalias, proxycap, proxycap-opaquearg, proxywrite, quotecaps, quoteview, refinealias, refinedtest, samcapability, samresult, searchdiag-explanation, selfref, seqargtype, specforward, speclocal, specparams, specreuse, specsource, specsuper, spliceviews, structuralarg, tastyspecialize, unioncaps; drops those nine, and lazycycle, nullreceiver, permitlazy and rootclassify (fixed upstream), givencache, inertcache, inlinedclosures, returnavoid, samcheck and tastyattrs (not needed from upstream #27643), readonlyadapt (fixed by upstream #27847) and splicesingleton (by #27872); neither stream carries macroalias (3.10.0 only), anonspec (only between upstream #26156 and #27648), prunecomplete (only before upstream #27247), inlinetraitprune (only between upstream #26842 and #27302), anonrecheck, boolunapply, inlineaccessor and quoteunshare (on main, only before upstream #27643), modulepath (on main, only before upstream #27889), or valuebased (only between upstream #27318 and #27461)

(The counts exclude `zflags`.)

### Keeping the documentation honest

The same fact is often stated in several places — the patches a stream carries
appear in the `Streams` column of `doc/README.md`; its upstream branch appears
in `mk/<stream>.mk`, `README.md` and in this file. Rather
than trying to remember every copy, **each fact has one source of truth and the
copies are checked against it**:

| Fact | Source of truth |
| ---- | --------------- |
| the patches, in order | the `patch` axis of `.jiku/config.tel` |
| what a patch does, at each upstream commit | `.jiku/data/` |
| where a patch applies | `patches/<patch>/meta` |
| which patches a stream carries | the bounds, at the stream's `UPSTREAM_SHA` |
| which `scala/scala3` commit a stream is built on | `UPSTREAM_SHA` in `mk/<stream>.mk` |
| which `scala/scala3` branch that commit is from | `UPSTREAM_REF` in `mk/<stream>.mk` |
| what a release is built for | `targets.txt` on the GitHub release (resolved by the Release workflow) |
| whether a patch has a reproduction | the filesystem, `doc/<patch>/repro*/` |
| which `-Z` name enables a patch | `config.Proscala`, as each stream builds it |

    bin/proscala-check           # exit 1 and list every divergence
    bin/proscala-check -v        # also show what passed
    bin/proscala-check --quick   # skip verifying the store, and deriving at each of its commits

It checks that the store's patches are a chain beginning with `zflags`, and agree
with the patch directories; that every `meta` line is well-formed and names a
commit inside the history window; that every patch has a message with its
trailer; that each commit of the store descends from the one it is beneath; and
that every stream gets every patch it carries, cleanly. The slow part
(skipped by `--quick`) runs `jiku check` on the store, and derives every patch
at every commit of the store, to see that each is as its bounds say; it notes,
without failing, where a patch is stale at such a commit.
It checks the feature table against what
the streams carry, the `Repro` column against the reproductions that actually
exist (and that each has its executable `test.sh`), the `Flag` column against the registry each stream builds, the stream
tables in `README.md` and this file against `mk/<stream>.mk`, the patch counts
quoted above, that no feature doc hard-codes a stream when its patch spans
several, and that every relative link resolves. Run it after touching any of
them; `.github/workflows/check.yml` runs it on every push and pull request to
`main`.

It checks structure, not prose: it cannot tell you that a feature doc has stopped
describing what its patch does, or that a bound's reason is right. That still
needs reading.

### Feature documentation

Every patch has a documentation directory, `doc/<patch>/`, containing
`doc/<patch>/<patch>.md` (the feature doc) and `doc/<patch>/repro/` with a
minimal reproduction: standalone source files, a `README.md` giving the compiler
flags and what happens with and without the patch, and a `test.sh` that is the
same thing in executable form (see *Testing the patches*) — or a `FIXME.md`
while no self-contained reproduction is known. A feature rather than a fix has
one too, showing what the feature does. `doc/README.md` indexes all features.
Patches themselves carry **only code** — no documentation files. Writing the doc
is part of developing a patch, not an afterthought — commit it with the patch.

Requirements for the doc file:

- A short `#` title, followed by a **single-sentence description** of the
  feature or bugfix on its own line at the top.
- Sections covering the **context** of the issue, **how to reproduce it**, and
  the **solution** — explained clearly enough for a reader who does not already
  understand the topic, focusing on the relevant details.
- A 2–4 minute read (roughly 400–800 words).
- **Code samples** that are understandable without external context — a minimal
  reproduction, and the key compiler change.
- Where it helps to explain the issue, an example of relevant
  [Soundness](https://soundness.dev) code, since most patches exist because
  Soundness exercises the compiler in ways upstream does not.

One doc covers every stream that carries the patch; where streams genuinely
differ, the directory carries a clearly named variant file.

## The tools

All need bash 4+, git and [`jiku`](https://github.com/propensive/jiku) (the
version in `etc/jiku-version`; `curl -fsSL
https://github.com/propensive/jiku/releases/download/<version>/install.sh | sh`
installs it); building additionally needs GNU make, `curl`, `tar`, `python3`,
`javac`, `jar` and a JDK ≥ 17, and the release artefacts `zip`.

### Building any upstream: `bin/proscala-tree`

    bin/proscala-tree 3.10                  # a stream: its pinned commit and config
    bin/proscala-tree 3.10.0                # a scala/scala3 release tag
    bin/proscala-tree main                  # a branch head (also lts-3.9, release-3.10.1, …)
    bin/proscala-tree 3.10.2-RC1-bin-20261010-bb20dff-NIGHTLY   # a nightly, by its version
    bin/proscala-tree 88be2f56a1            # any commit
    bin/proscala-tree 3.10.0 --plan         # just say how each patch stands there
    cd worktrees/3.10.0 && make             # build every module jar

`bin/proscala-tree <target> [<dir>]` resolves the target to a `scala/scala3`
commit, derives the patches for it (see *Deriving the patches for a target*),
makes one commit per patch above that commit — each with the tree the store has
after that patch, and the patch's message — so `git log` reads like the patch
list, creates a git worktree at `<dir>` (default `worktrees/<target>`) at the last
of them, and overlays the build from this checkout's
`HEAD` (`bin/proscala-overlay` copies the Makefile, the build configs, the
vendored Scala.js IR — the stock or scala-wasm IR, by whether the tree carries
the WASM/WIT sources — and the other build inputs in as untracked, git-excluded
files).

A stream builds with its own, hand-tested `mk/<stream>.mk`. Any other target gets
`mk/target.mk`, written by `bin/proscala-buildconf` from the tree's own sbt
build: it starts from the stream config whose module layout matches (3.10's if
the tree has the `scala3-directives-parser` module, else 3.9's) and takes
upstream's reference compiler, Scala.js version and ASM flavour (shaded
`scala-asm` or `org.ow2.asm`, for the tree, and whatever the reference
compiler's published POM depends on); everything else stays at the stream's
values. Its version is `<upstream base version>-bin-<commit>-propensive`, which
can never be published. A Scala.js version without vendored IR is added by
`bin/proscala-vendor-ir <version>` (only needed for a tree without the `wasm`
patch, which brings its own IR).

`make` then downloads the reference compiler and third-party jars from Maven
Central, compiles each module with that reference compiler, and lays out its
artefacts under the tree's `release/<name>/`, where `<name>` is the tree's
directory name:

- `release/<name>/lib/`  — **the published jars**: everything we build (compiler,
  stdlib, tasty-core, repl, staging, tasty-inspector, sbt-bridge,
  presentation-compiler, our Scala.js libraries, tasty-core and the
  supplementary proscala-library for Scala.js and Scala Native too, our build
  of Scala Native's compiler plugin and standard library, …) plus
  the Scala.js / scala-wasm runtime jars, so a downloaded release can run
  Scala.js / WASM output
- `release/<name>/deps/` — the remaining third-party runtime jars (jline, guava,
  lsp4j, …), needed to run the compiler locally but not published
- `release/<name>/bin/`  — `scalac` / `scala` launchers whose classpath spans
  both `lib/` and `deps/`, so the local distribution runs as-is

One difference from upstream's published library follows from compiling the
standard library with the reference compiler. Since upstream #27696 the sources
of `Function3`..`Function22` come in two versions: `library/src-bootstrapped`,
capture checked, which upstream's published library is built from and which
the reference compiler cannot compile (3.10.2-RC2 does not finish), and
`library/src-non-bootstrapped`. The JVM `scala-library` takes the latter, so
its `curried` and `tupled` on those classes lack the capture-checked
signatures; the Scala.js and Scala Native libraries, compiled by the tree's own
compiler, take the former.

Intermediate classes go under `.build/<name>/`; downloaded Maven jars are shared
under `.build/jars`. Useful targets: `make deps` (fetch dependencies only),
`make tarball` (build, then bundle the published jars into a single
`release/<name>/proscala-<version>.tar.gz`), `make release-jars` (copy each
published jar to `release/<name>/jars/<artifactId>-<version>.jar`, under its Maven
name — a release attaches the tarball and these jars), `make clean` /
`make distclean`. The build config is read from the tree's `.proscala-stream`;
override the output name with `make BRANCH=<name>`. The overlay comes from the
*committed* `HEAD` of this checkout, so commit a build change before rebuilding a
tree with it.

Other modes: `--only <patch>` gives just `zflags` and one patch, to build it in
isolation (its change is applied to what `zflags` leaves, so it must not rest on
the patches between); `--allow-stale` builds with stale patches as they stand;
`--allow-missing` builds without patches the store has nothing for at the target
(and names them); `--reset` rebuilds an existing tree, but refuses if the tree
holds any commit whose change is neither what it was when the tree was built nor
what the store has now (each tree records what each of its commits changed, so a
tree that is merely out of date is never mistaken for one holding work).

### Writing patches back: `bin/proscala-export`

    bin/proscala-export 3.10                # the tree worktrees/3.10
    bin/proscala-export 3.10.0 --adapt      # this upstream needs a patch done differently
    bin/proscala-export 3.10 --revise       # a change to the patch itself

`bin/proscala-export <dir or target>` reads the tree's commits above its
upstream base — each must be an ordinary commit with a `Proscala-Patch:`
trailer, at most one per name, in the store's order — and checks in every patch
whose commit no longer changes what it did when the tree was built, at the base:

- a change of **context only** (the patch's own `+`/`-` lines are unchanged: the
  tree was rebased, or a stale patch was looked at and left) is checked in at once;
- a **new patch** is checked in at once, and joins the chain where the tree has it;
- any other change must be qualified: **`--adapt`** says this upstream needs the
  patch done differently, and checks it in at the base, for that commit and every
  later one; **`--revise`** says the patch itself changed, and checks the change in
  at the earliest commit, among those the base descends from, at which the store
  has the patch and the change still fits, so that every commit after it gets the
  change. A line of history which forked before that commit still carries the old
  change, and export names each: make the change there too.

`--obsolete <patch>` records that the tree no longer carries a patch because
upstream made it unnecessary (`obsolete-from` the base); `--remove <patch>`
deletes a patch altogether. A patch the target should carry but the tree lacks is
an error otherwise, so a patch can never vanish by accident. Before writing
anything, export proves the result: deriving the patches at the base anew must
rebuild the tree, and each of its commits, exactly. It also refuses to export a
tree that is out of date — one still holding a patch exactly as it was built,
which the store has changed since — since that would silently undo the change;
rebuild such a tree with `--reset`. It writes each patch's `message` from its
commit. Export commits nothing: review `git diff` on `main` and commit it.

### Coverage: `bin/proscala-coverage` and `bin/proscala-fill`

    bin/proscala-coverage                   # streams, release tags, branch heads
    bin/proscala-coverage 3.10.0 main       # just these
    bin/proscala-fill 3.10.0 3.10.0-RC3     # confirm the stale patches that are right

`bin/proscala-coverage [<target>...]` derives the patches for each target (by
default the streams, every `scala/scala3` release tag from 3.9.0-RC1 on, and the
heads of `main`, `lts-3.9` and the release branches) and lists, per target, the
patches that are in range but stale or missing: the gaps. It exits 1 if there are
any. `.github/workflows/coverage.yml` runs it weekly and on demand, and builds a
few targets end to end.

`bin/proscala-fill <target>...` closes the gaps that are safe to close: each
stale patch is confirmed — checked in at the target as it stands — but only if
its `+`/`-` lines there are exactly those it has at the commit it is carried
from, because a patch can still do something different when upstream edited the
lines around it. Those that differ are listed (`--accept-changed` confirms them
too, for review); a missing patch needs a person. It also takes out, at the
target, any patch which its bounds exclude but the store still has there.

### Testing the patches: `bin/proscala-test`

    cd worktrees/3.10 && make && cd ../..
    bin/proscala-test worktrees/3.10                 # every patch the tree carries
    bin/proscala-test worktrees/3.10 --only aliascap -v
    bin/proscala-test worktrees/3.10 --stock 3.10.0  # do the reproductions reproduce?

`bin/proscala-test <tree>` tests a built tree's patches, against the compiler in
its `release/<name>/`. For each patch the tree carries, it runs:

- **its reproductions** — each `doc/<patch>/repro*/test.sh`, in a scratch copy of
  its directory. A spec says what must happen with the patch and, where it can be
  shown, without it:

  ```bash
  ZFLAG=-Zalias-captures            # the patch's -Z flag; omitted if always on

  with_feature() {                  # must hold for Proscala, with $ZFLAG
    compiles $ZFLAG -d . defs.scala
    compiles $ZFLAG -cp . -d . lib.scala
    compiles $ZFLAG -cp . -d . client.scala
  }

  without_feature() {               # upstream's behaviour: the bug
    compiles -d . defs.scala
    compiles -cp . -d . lib.scala
    fails_with 'is not visible from any in type raises' -cp . -d . client.scala
  }
  ```

  with the helpers `compiles`, `fails_with <regex>`, `reports <regex>` (output
  must match, success or not), `runs <regex> <classpath> <main>`, `fail`,
  `skip` and `upstream_has <commit>` (whether the compiler under test is built
  from an upstream with that commit, for a spec whose result an upstream change
  alters), and `$DIST`, `$COMPILER_CP` and `$SCALA_VERSION` for anything else. A
  gated patch's `without_feature` is run too, on the same compiler without the
  flag, which proves the gate.
- **its own tests** — every upstream-style test the patch adds under `tests/`,
  compiled as upstream's test runner would: upstream's default options (tree
  checking included), the directory's extra ones (capture checking for
  `*-custom-args/captures`, explicit nulls for `explicit-nulls/*`, …) and the
  file's own `//> using options`; files named `*_1`, `*_2`, … compile in
  separate runs, in order. A `pos` test must compile; a `neg` test must report
  errors on exactly the lines marked `// error`; a `warn` test must compile,
  with warnings on exactly the lines marked `// warn`.

`--stock <version>` runs every `without_feature` against upstream's published
compiler instead (fetched with `cs`), which must show the bug: it proves that a
reproduction reproduces, and, run against a newer upstream, reveals a patch that
upstream has made unnecessary. The release workflow runs `bin/proscala-test` on
every target before releasing anything, and the Coverage workflow on its builds
of upstream `main` and `lts-3.9`. Both build with JDK 21 and run the tests on
JDK 25: a reproduction may need a newer JDK than the build does (`permitlazy`'s
needs 25), and skips itself on an older one.

### Bolt codes: `bin/proscala-bolt`

    bin/proscala-bolt mk/bolt-codes.tel worktrees/3.10 worktrees/3.9   # assign what is new
    bin/proscala-bolt --check mk/bolt-codes.tel worktrees/3.10        # exit 1 if anything is unassigned

Under `-Zbolt-codes` (the `boltcodes` patch) every error and warning carries a
bolt code, `↯/p.7.40`. The messages upstream does not number are known by the
template of the `em"..."` string that makes them, and `mk/bolt-codes.tel` — which
the build puts in the compiler's jar — gives each template its code.
`bin/proscala-bolt <registry> <tree>...` (Python 3) reads the templates out of
each tree and appends those the registry lacks, with the next free number of
their subdivision; it never renumbers, and a code is never reused. Run it when a
stream moves to a new upstream, newest tree first. `mk/bolt-codes.tel` is the
record of Proscala's codes — the `bolt` repository's index names it, and holds
no copy — in that repository's `bolt` schema: each subdivision and error has a
name in kebab-case (`type-mismatch`, from upstream's `TypeMismatch`), and the
tool keeps whatever documentation is written beneath a code.

`make` runs the `--check` before it compiles the compiler, and **fails if any
message in the tree has no code**: assign the new ones (the command above),
commit the registry, and rebuild the tree. `make BOLT_CHECK=` skips the check,
for a tree that is only being tried; its new messages are then `↯/p.2.1`.

### Covering a new target

To support an upstream commit that has gaps (say a new release candidate):

1. `bin/proscala-coverage <target>` lists the gaps; `bin/proscala-fill <target>`
   closes the ones it safely can.
2. For each gap left, decide whether the patch is needed there at all. If
   upstream fixed the problem, or the problem does not exist yet on that line,
   add the bound to `patches/<patch>/meta`, with its reason (and run
   `bin/proscala-fill <target>` again, which takes the patch out there).
3. Otherwise put the patch right: `bin/proscala-tree <target> --allow-stale
   --allow-missing` builds the tree with the stale patches as they stand and
   without the missing ones. Fix each stale patch's commit (`git commit --fixup`,
   then `git rebase -i --autosquash`); make each missing one — cherry-pick its
   commit from a tree of another upstream which has it, or redo the change — and
   commit it with the `Proscala-Patch:` trailer in its place in the order
   (`git rebase -i` to move it). Then `bin/proscala-export <target> --adapt`.
4. Build the tree, run `bin/proscala-test` on it, run `bin/proscala-check`, and
   commit on `main`.

### Everyday workflow

1. **Develop.** `bin/proscala-tree <stream>` (or any target) and work in the
   tree, committing as you go. Unfinished work can be pushed to any branch as a
   backup.
2. **Shape it into a patch.** Squash the work into one commit (`git rebase -i`)
   whose message explains the change and ends with `Proscala-Patch: <patch>`. Put
   it where it belongs in the series: after anything it genuinely depends on;
   otherwise anywhere — the end is simplest. To change an existing patch, fold the
   change into that patch's commit (`git commit --fixup=<commit>` then
   `git rebase -i --autosquash`).
3. **Export, document, test, check.** `bin/proscala-export <target>` (with
   `--revise` for a change to an existing patch); give a new patch the bounds it
   needs; write `doc/<patch>/<patch>.md` and its reproduction, with `test.sh`;
   add the patch's row to `doc/README.md`; run `bin/proscala-test` on the built
   tree (and with `--stock` where upstream has a release) and
   `bin/proscala-check`; then commit the patch, its doc and its row together on
   `main`.
4. **Other upstreams.** A new patch at first has one version, so other targets
   may report it missing — it is checked in on one line of history only: run
   `bin/proscala-coverage`, and cover the targets that matter (above), at least
   the other stream.
5. **Release.** `bin/proscala-release <x.y.z>` (see *Proscala version numbers*
   for which number, and *Releases*).

### Keeping up with upstream

Moving a stream onto a newer upstream commit is covering a new target and then
pointing the stream at it:

    bin/proscala-coverage <new-sha>          # the gaps, if any
    bin/proscala-fill <new-sha>              # the safe ones
    # cover the rest as above, then set UPSTREAM_SHA in mk/<stream>.mk
    bin/proscala-check; bin/proscala-tree <stream> --reset; build and test

What was checked in before stays: the stream's previous commit, and every other
upstream the patches covered, still build exactly as before. Alternatively,
rebase an existing tree onto the new commit (`git rebase --onto <new-sha>
<old-base>` inside it, which gives git true merge bases for every patch) and
export it; patches whose `+`/`-` lines survive unchanged are checked in without
further ado, the rest need `--adapt`. Nothing is force-pushed.

### Changing the build

The build lives only on `main` and is overlaid into a tree when it is made, so a
build change (the `Makefile`, `mk/<stream>.mk`, vendored sources) is a **single
commit on `main`**. Rebuild a tree's overlay to pick it up
(`bin/proscala-tree <target> --reset`).

### Proscala version numbers

Proscala has its own version, independent of the Scala it patches. A Proscala
version names a **set of features** — the patches, each with the guarantee its
doc states — and each release is built for many upstreams, on each of which every
feature is *the same feature*, adapted: the patch as it has to be there, or no
patch at all where upstream already provides the guarantee. Versions follow
[semantic versioning](https://semver.org), with the public interface being what
users of Proscala on a given upstream can rely on beyond that upstream: the
features and their documented guarantees, the `-Z` flag names, the
`proscala-library` API, machine-readable output (`semdiag`'s XML), and which flags
change what is pickled (`doc/compatibility.md`).

| Change | Increment |
| ------ | --------- |
| a feature checked in at, or bounded for, more upstreams | patch |
| a patch dropped where upstream now meets its guarantee | patch |
| a fix making a feature meet its documented guarantee | patch |
| a new always-on crash, hang or spurious-error fix (it only turns rejected programs into accepted ones) | patch |
| a new `-Z` feature, new `proscala-library` API, an additive XML change | minor |
| a feature removed, a flag renamed, a guarantee weakened | major |
| a gated feature made always-on (code that never opted in changes) | major |
| flagged code pickling differently, so it no longer links with the previous version's | major |
| an incompatible XML change, or `proscala-library` API removed | major |

Two consequences follow. A `-Z` flag whose feature upstream has made redundant
stays registered on that upstream, accepted and doing nothing, since dropping it
would break builds that pass it (under `-Werror`, fatally); removing it is a major
change. And covering a newly released upstream, which needs patches adapted to it,
is a patch release: 1.0.1 is 1.0.0's features on more Scala versions.

### Releases

    git tag 1.0.1 && git push origin 1.0.1  # a release: the tag is the trigger
    bin/proscala-release 1.0.1              # the same, after making the checks here first
    bin/proscala-release 1.0.1 --dry-run    # check everything, and say what it would do
    bin/proscala-release 1.0.1 --targets    # what it would be built for

A release is a **tag `<x.y.z>` on `main`**, a plain version as for every
Propensive project, built for every `scala/scala3` final release `3.<y>.<z>` with
`y` ≥ 9, and for a **snapshot** of every upstream branch developing a version that has not been released yet — `main`, each
`lts-3.<y>` and each `release-3.<y>.<z>`, from 3.9 on — as it is when the release
is cut. A release branch drops out once its version is tagged, and is then
covered as a release. Each build's version puts the upstream first, then `-pro-`
and the Proscala version:

| Upstream (on 2026-10-12) | Version |
| ------------------------ | ------- |
| release 3.9.0 | `3.9.0-pro-1.0.0` |
| release 3.10.0 | `3.10.0-pro-1.0.0` |
| `lts-3.9`, developing 3.9.1 | `3.9.1-0bc121c5fd74a034-pro-1.0.0` |
| `release-3.10.1`, developing 3.10.1 | `3.10.1-60c03047d6043474-pro-1.0.0` |
| `main`, developing 3.10.2 | `3.10.2-88be2f56a1103b0e-pro-1.0.0` |

**Holding a branch back.** A branch's head can need patches covered which there
is not yet time to cover, and a release is for all its targets or none. A line
in `etc/snapshot-pins` holds one branch back until it is covered: `<branch>
<full commit>` builds the branch at that commit, which must be on it, instead of
at its head; `<branch> -` leaves the branch out. Each line ends with a `#`
comment giving the reason, and is removed once `bin/proscala-coverage <branch>`
is clean. `bin/proscala-release <x.y.z> --targets` shows the effect.

A snapshot is named after the version its branch develops (upstream's
`developedVersion`) and the first 16 hex digits of the commit
(`PROSCALA_HASH_LENGTH`), which identify it with no realistic risk of a clash. The
`3.x.y` at the front is not decoration: sbt treats a `scalaVersion` as Scala 3
only if it starts with a full `3.x.y` — anything else (a bare hash, `3-…`,
`3.10-…`) makes it fetch the Scala 2 compiler, or a `scala3-library_<version>`
that does not exist — and `_` or `+` as the separator break resolution the same
way (all tested with sbt 1.11). So a project uses Proscala 1.0.0 on Scala 3.10.0
with `scalaOrganization := "dev.propensive"` and
`scalaVersion := "3.10.0-pro-1.0.0"`.

**Pushing the tag is the whole procedure.** It runs
`.github/workflows/release.yml`:

1. **plan** checks that the tag is on `main` (any other tag is ignored) and runs
   `bin/proscala-release <x.y.z> --verify` on the tagged commit: the version must
   be greater than every earlier release, `bin/proscala-check` must pass, and
   every target must get every patch it should, cleanly (no gaps: `bin/proscala-coverage`).
   It resolves the targets — the snapshot branches as they are at that moment.
2. **build**, for every target in parallel: builds the tree for the target's
   commit with `bin/proscala-tree`, and the release artefacts in it, cleanly
   (`make … tarball release-jars maven-repo`; see *What a release contains*),
   then tests the patches against it (`bin/proscala-test`). Nothing leaves the
   runner yet.
3. **publish**, only once every target has built: creates the GitHub release
   `<x.y.z>`, with every target's tarball, jars and Maven repository, a
   `targets.txt` naming the upstream commit each was built from
   (`<spec> <commit> <version>` lines — the record of what a release is built
   for), and notes listing each target's `scalaVersion` and how to use them.
4. **untag**, if anything failed before the release was created: deletes the
   tag, so that the same version can be pushed again once `main` is fixed. A
   version means the bytes of a *published* release; a tag whose release never
   existed means nothing, and is the one thing ever deleted from `origin`. If a
   GitHub release exists despite the failure, the tag is kept and the job fails,
   for a person to look at.

A tag pushed again while its first run is still going replaces that run: the
older run is cancelled, and it deletes only the tag it was started by, so the
tag pushed since is left to its own run. Nor does a run publish for a tag which
is no longer the one it was started by.

So a release publishes for all its targets or for none. `bin/proscala-release
<x.y.z>` makes the same checks locally, for a fast answer, then tags and
pushes; it refuses unless `HEAD` is `origin/main` and nothing tracked is
uncommitted. Run by hand from the Actions tab (`workflow_dispatch`, giving a
version), the workflow is a dry run: it plans and builds every target and
publishes nothing. Only a tag releases, so editing `release.yml` never cuts a
release.

The streams (`mk/<stream>.mk`) no longer release: they are development pins,
with hand-tested build configs. Releases before 1.0.0 were made per stream, as
`<upstream base>-p<n>` (the last were `3.9.1-dev-p20` and `3.10.1-dev-p17`).

### What a release contains

Releases go to **GitHub Releases only**; nothing is published to Maven Central.
For each target, a release attaches three kinds of asset, built by the
release-artefact targets in `mk/publish.mk` (overlaid with the rest of the
build, so a change to them is a single commit on `main`):

    make VERSION=<v> tarball        # proscala-<v>.tar.gz: lib/ of the jars we build, plus the Scala.js runtime
    make VERSION=<v> release-jars   # each published jar, under its Maven name
    make VERSION=<v> maven-repo     # proscala-<v>-maven.zip: a Maven repository of them

The Maven repository is what makes the fork usable as a drop-in replacement:
unzip each target's into one directory, name it as a resolver, and sbt's
`scalaOrganization := "dev.propensive"` swaps the fork in wholesale. sbt also
fetches `scaladoc_3` from that organisation, which Proscala does not build, and
the compiler bridge from `org.scala-lang` regardless, so two more settings are
needed (tested with sbt 1.11):

```scala
val proscala = file("/path/to/proscala-repo")   // the unzipped proscala-<version>-maven.zip
resolvers         += "proscala" at proscala.toURI.toString
scalaOrganization := "dev.propensive"
scalaVersion      := "3.10.0-pro-1.0.0"
// sbt also wants these two, which Proscala does not provide as it expects:
excludeDependencies += "dev.propensive" % "scaladoc_3"   // no scaladoc is built
scalaCompilerBridgeBinaryJar := Some(proscala / s"dev/propensive/scala3-sbt-bridge/${scalaVersion.value}/scala3-sbt-bridge-${scalaVersion.value}.jar")
```

Twenty artifacts are in each repository, under the group `dev.propensive`, at
the target's version (`<scala version>-pro-<x.y.z>`). Fourteen carry **the same artifact names as the mainline
Scala releases**: `scala-library`, `scala3-library_3`, `scala3-interfaces`,
`tasty-core_3`, `tasty-core_sjs1_3`, `scala3-compiler_3`, `scala3-directives-parser_3`,
`scala3-staging_3`, `scala3-tasty-inspector_3`, `scala3-repl_3`,
`scala3-sbt-bridge`, `scala3-presentation-compiler_3`, `scalajs-scalalib_2.13` and
`scala3-library_sjs1_3`; matching the mainline names is what lets sbt's
`scalaOrganization := "dev.propensive"` swap the fork in wholesale. Two are the
fork's own: `proscala-library_3` and `proscala-library_sjs1_3`, the
**supplementary library** holding the standard-library additions
(`scala.Literate`, `scala.Spreadable`, `scala.Gatherable`, `scala.Universal`, `scala.Primitive`, `scala.caps.SharedUnscoped`,
`scala.annotation.internal.diagnostic`, `scala.annotation.internal.distinct`)
from `library-proscala/src` in the tree (added by patches), built into their own jar so
`scala-library` stays byte-identical to upstream's from the same sources.
Consumers add it beside a `scala3-library`, and the compiler finds its classes
by name, so nothing else depends on it. Four are for Scala Native:
`nscplugin_3` and `scalalib_native0.5_3`, Scala Native's compiler plugin and
standard library as this build makes them, and `tasty-core_native0.5_3` and
`proscala-library_native0.5_3`, those two modules compiled to NIR (see *The
Scala Native artifacts*). A WASM tree adds a twenty-first,
`scalajs-library_2.13` — see below. Every release target from Scala.js 1.22.0
on carries the `wasm` patch, so a release has twenty-one for each.

Each artifact gets a POM and a sources jar, with md5/sha1 checksums. A GitHub
release can be edited or deleted, but its tag should not be reused: a version,
once released, means those bytes.

The POM dependency graph is derived from the same `mk/<stream>.mk` variables the
compile classpaths use, so a version bump moves the POMs with it and there is no
second copy to drift. It matches the graph Soundness already resolves the fork
through (the `repo` task in its `build.mill`), plus the two modules Soundness
does not use.

#### The Scala Native artifacts

`tasty-core` and `proscala-library` are the two modules a program that is not
the compiler can want on a platform other than the JVM — a tool reading TASTy,
and any code compiled by the fork (whose `ThrowTactic`-style capability
classifiers extend `scala.caps.SharedUnscoped`) — so they, and only they, are
built for Scala Native as well as Scala.js.

Scala Native has two parts which depend on the Scala version: its compiler
plugin, `nscplugin`, which is built against one compiler's internals, and its
standard library, `scalalib`, which is that version's library compiled to NIR.
Scala Native publishes both for released Scala versions only, so a snapshot of
a branch has neither, and a plugin for a nearby version does not do (the one for
3.10.0 fails on a later compiler with a `NoSuchMethodError`). So **the build
makes both itself, for every tree**, from Scala Native's sources at
`SN_VERSION`, unchanged but for the one line noted below, (in the `Makefile`), which it downloads from GitHub at that tag.
There is still no fork of Scala Native. Step 12d of the Makefile, with
`bin/proscala-native` for what is not a compiler invocation:

- **the plugin** — the sources of `nscplugin` and of the `nir` and `util`
  modules it is compiled with, compiled by the tree's own compiler. One file,
  `CompilerCompat.scala`, bridges the compiler's internals, and Scala Native
  keeps a copy of it per range of Scala versions (`scala-between_3.10.1_3.10.1`,
  `scala-since_3.10.2`, …): the build takes the one whose range holds the tree's
  version, or the nearest before it for a version Scala Native has not met.
  A branch can be named for a version whose compiler it does not have yet:
  `lts-3.9` develops 3.9.1 and is 3.9.0 and one commit, while what will be
  3.9.1 is on `release-3.9.1`, which Scala Native 0.5.14's sources for 3.9.1
  are written against. `SN_SCALA_VERSION` is the Scala version these sources,
  and the library's patches below, are chosen for: the tree's own, except that
  the `Makefile` takes 3.9.0 for a 3.9 tree without the compiler change it
  looks for (whichever config the tree is built with: one of `lts-3.9` which
  is not the stream's has `mk/target.mk`, based on `mk/3.10.mk`).
  One line of one source is changed, for a tree from 3.11.0 on: upstream #27692
  made the compiler's tree operations extension methods, which an import in
  `PostInlineNativeInterop.scala` then hides, and no Scala Native release
  follows that yet (`plugin_src` in `bin/proscala-native`, which says what it
  did). It goes with the first `SN_VERSION` that compiles without it.
- **the standard library** — the tree's `library/src`, with Scala Native's
  patches for the version (`scalalib/overrides-3.10.1`, `-3.10`, `-3`: the most
  specific directory with a patch for a source wins) applied by `git apply`,
  compiled with that plugin, keeping only the `.nir`. The Scala 3 compiler emits
  no specialised classes, so the NIR of those (`Function1`, `Tuple2`, … — the
  list is `overridenFiles` in Scala Native's build) comes from Scala Native's
  published Scala 2.13 library, as it does in Scala Native's own build.
- **the two modules**, compiled with the plugin and typed against the fork's
  `scala-library` and Scala Native's runtime libraries (`javalib`, `nativelib`,
  `auxlib`, `clib`, `posixlib`, `windowslib`), which do not depend on the Scala
  version: the published POMs depend on those at `SN_VERSION`, and a consumer
  resolves them from Central.

A patch which does not apply, or a plugin which does not compile, fails the
build: a release is never silently without Scala Native. So does a plugin which
compiles but does not fit — the variant for 3.10.1 compiles on 3.10.1-RC1, and
there emits every class without its methods, as Scala Native's own published
plugin does — which the build detects by size: the library's classes are within
a few per cent of the same classes in Scala Native's 2.13 library, or the build
stops. That is how a change to
the compiler's internals on upstream `main`, which Scala Native has not followed
yet, shows itself — in the weekly Coverage build of `main` before it does in a
release. The remedy is a newer `SN_VERSION`, once Scala Native has one that
follows the change.

A consumer names our plugin and our standard library where it would have named
Scala Native's: `dev.propensive:nscplugin_3` and
`dev.propensive:scalalib_native0.5_3`, at the target's version, in place of
`org.scala-native:nscplugin_<scala version>` and `scala3lib_native0.5_3`. The
runtime libraries and the linker (`tools`) are Scala Native's own, at
`SN_VERSION`; the NIR they read is versioned by Scala Native, so they must be at
that version too.

#### The Scala.js artifacts

Two wrinkles here, both stemming from the same thing: on the classpath, Scala.js
artifacts must be present exactly once, because the linker treats a class defined
in two jars as a duplicate definition and refuses it.

**The stdlib.** `scalajs-library_2.13` depends on `scalajs-scalalib_2.13` — the
Scala 2.13 Scala.js stdlib. Upstream publishes *its* Scala 3 stdlib to that
**same coordinate** at the Scala version, so version-conflict resolution evicts
the 2.13 one; that is why a Scala 3 artifact carries a `_2.13` suffix at all.
Our `dev.propensive` artifact is a different coordinate, so nothing is
evicted. On a **stock tree** our `scala3-library_sjs1_3` POM therefore carries an
explicit `<exclusion>` on the dependency that drags the 2.13 one in, with the
excluded group following the tree (`org.scala-js`, or `io.github.scala-wasm` on
the scala-wasm fork).

**The library itself, on a WASM tree.** The `$(SJS_LIB_SHIP)` recipe does not
merely add to the Scala.js library: it *replaces* its `scala/scalajs/wit/package*`
with Proscala's — the fork's version has only `native`, ours adds nine `wit*`
intrinsics including `witImportCall` — and *deletes* all of
`scala/scalajs/wasi/*`, so those facades reach the classpath only from the
scalalib. That single provenance matters: mixed provenance reorders WIT variant
cases, so (for example) `wasi:http`'s `get` encodes as the `post` discriminant —
a silent miscompilation, not an error.

Neither half can be shipped as an extra jar beside the stock library: the wit
package would be a duplicate class rather than an addition, and nothing can
remove entries from someone else's jar. So a WASM tree ships the patched
library as `dev.propensive:scalajs-library_2.13`, at the Scala version, and
consumers resolve that instead — the same substitution Soundness makes locally in
its `build.mill` `repo` task. Its POM records the provenance and the Apache-2.0
licence of the original.

A pleasant consequence: with library *and* scalalib both under `dev.propensive`,
no stock Scala.js artifact enters our graph at all, so on a WASM tree the
`<exclusion>` above is unnecessary and is not emitted.

**The specialized classes.** The JVM `scala-library` takes `Tuple2`, `Function1`
and the other classes listed in `project/ScalaLibraryFilesToCopy.scala` from the
reference library, where they are the Scala 2.13 classes with their specialized
variants (`Tuple2$mcII$sp`, …), which the Scala 3 compiler does not generate from
the sources. The compiler reads those classes whatever the platform, so code
compiled with `-scalajs` refers to the variants too, and the scalalib must hold
their IR, or `(1, 2)` does not link. Step 11 of the Makefile therefore takes the
IR of the same classes from the Scala 2.13 scalalib of the tree's Scala.js
(`$(SCALAJS_GROUP):scalajs-scalalib_2.13:$(SCALA2_VERSION)+$(SCALAJS_VERSION)`),
and adds whatever else that jar holds which ours lacks, as upstream's
`ScalaLibraryPlugin` does; it then fails the build if a specialized class of the
JVM library is left without IR. Releases up to 1.7.0 lacked 271 of the 367
(issue 128).

The development streams:

| Stream | Tracks |
| ------ | --------------------------- |
| `3.9`  | `scala/scala3 lts-3.9`       |
| `3.10` | `scala/scala3 main`          |


The release workflow needs no secrets: its GitHub token has `contents: write`
(declared in the workflow). Three
workflows run on the fork, all from `main`: `Release`
(`.github/workflows/release.yml`, on a release tag or by hand as a dry run),
`Check` (`.github/workflows/check.yml`, on pushes and pull requests to `main`,
running `bin/proscala-check`) and `Coverage` (`.github/workflows/coverage.yml`,
weekly and by hand: `bin/proscala-coverage`, and builds of upstream `main` and
`lts-3.9` with the patches). The scala/scala3 CI workflows that the retired
code branches inherited were disabled at the repository level; no branch carries
them now, and a generated tree's `.github/` is never pushed.
