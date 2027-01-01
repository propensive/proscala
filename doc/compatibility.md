# Compatibility

What using Proscala means for your source code and your published artifacts.
This document answers the four questions anyone weighing an adoption asks,
then groups every change the fork carries by the answers. The categories of
*acceptable* change are described in [philosophy.md](philosophy.md); this is
the companion assessment of their consequences.

The four questions:

1. **Does existing Scala source compile under Proscala, unchanged in
   meaning?** Yes — this is the fork's invariant — with two deliberate,
   narrow exceptions described under "Where the compilers disagree" below,
   both of which reject only code exploiting an upstream soundness leak.
2. **Does source written against Proscala compile under vanilla Scala?**
   That depends on which features it uses; each category below says.
3. **For source both compilers accept, are the artifacts identical?** By
   default, yes, byte for byte. The exceptions are enumerated exhaustively
   below, and all are confined to runs using experimental capture checking
   or an opt-in flag.
4. **Can vanilla toolchains consume Proscala-produced artifacts?** The fork
   does not change any format: classfiles are conformant JVM classfiles and
   TASTy uses upstream's version number unmodified (the compiler identifies
   itself with a `-propensive` version suffix). Consumability turns on one
   thing only: whether an artifact *refers to* a library type that exists
   only in Proscala's standard library.

Everything Proscala adds is opt-in — behind a `-Z` flag
([zflags](zflags/zflags.md)), an annotation, an `@experimental` library
type, or an experimental language feature. Compiling an existing codebase
with Proscala and none of these enabled produces artifacts indistinguishable
from vanilla output. Every change that alters what the compiler *produces*
for code it already accepted, or that rejects code vanilla accepts, is
behind a `-Z` flag; the flags and the module-boundary rule they carry are
in "The `-Z` flags" below.

## Diagnostics only

[semdiag](semdiag/semdiag.md) (`-Zsemantic-diagnostics`) changes what the
compiler *prints*, never what it produces: without the flag, output is
byte-for-byte unchanged; with it, only the console stream differs.
[searchdiag](searchdiag/searchdiag.md) changes which *message* an already-
failing implicit search reports — search outcomes, and therefore emitted
code and TASTy, are unchanged. Neither affects any of the four questions
for code that compiles.

[searchdiag-explanation](searchdiag-explanation/searchdiag-explanation.md)
(`explanation-givens`) is of the same kind, with one difference: a given marked
`@internal.explanation` is removed from every search, so a given so marked
whose macro *succeeded* would be found without the flag and not with it. The
annotation is for a given which always aborts, as Frontier's does; for such a
given the flag changes only which message a failing search reports, and how
long a succeeding one takes. Like `diagnostic`, the annotation lives in
`proscala-library`.

The one footnote is searchdiag's annotation: `@scala.annotation.internal.diagnostic`
lives in Proscala's supplementary `proscala-library` jar, so a source file
naming it does not compile without that jar, and the annotated given's own
TASTy mentions the class. This costs downstream users nothing: the annotation is compile-time
only (never loaded at runtime, no classfile attribute), and a vanilla
consumer of such a library simply gets the ordinary "no given instance"
message where a Proscala consumer gets the custom one.

## Debug metadata

[smap](smap/smap.md) (`-Zinline-source-maps`) is the only feature that
changes emitted JVM classfiles for code both compilers accept — and only
their metadata: it populates the standard `SourceDebugExtension` attribute
(JSR-45) and gives inlined code synthetic `LineNumberTable` entries past
the end of the primary source. Instruction streams and TASTy are unchanged.
The classfiles are fully conformant; the JVM ignores the attribute, and
JSR-45-aware debuggers resolve it. The one visible caveat: a raw stack
trace through inlined code shows the synthetic line numbers — remapping
them through the SMAP is the consumer's job.

## Accepting more programs

The bug fixes — the large majority of the fork — move programs from
"crash, hang, or spurious error" to "compiles". For code vanilla Scala
already compiled, they change nothing; code that *needs* them will not
compile under a vanilla compiler until the fix is upstreamed, which is the
intended fate of every one of them. Their artifacts are ordinary in format.

Two gradations matter:

- Around two dozen of the fixes fire only under
  `-language:experimental.captureChecking` (some further gated on
  `-Ycc-new` or separation checking). If you don't use capture checking,
  they are inert.
- The always-on fixes ([nullreceiver](nullreceiver/nullreceiver.md),
  [permitlazy](permitlazy/permitlazy.md), [anonspec](anonspec/anonspec.md),
  [macroalias](macroalias/macroalias.md), [modulepath](modulepath/modulepath.md),
  [prunecomplete](prunecomplete/prunecomplete.md),
  [integratemap](integratemap/integratemap.md),
  [staleread](staleread/staleread.md)) fire only where the unpatched
  compiler crashed or rejected outright, so they cannot change the output
  of previously-working code.

The cc fixes that change *which* capture annotations a cc-compiled
artifact carries — corrected ones rather than the spurious ones vanilla
infers — are not always on: each is a `-Z` flag, and the next section says
what enabling one commits a build to. The format is identical either way,
and capture checking is experimental on both compilers, so such artifacts
were already outside vanilla's stability guarantees; Proscala changes their
content for the better, not their nature.

## The `-Z` flags

Twenty features are enabled by name with `-Z<name>` (`-Zunion-captures`, say; a bare `-Z` lists them)
([zflags](zflags/zflags.md) has the mechanism and the full table); with a
name absent, the compiler runs upstream's code at every site the feature
touches. What matters for compatibility is the *scope* of each flag's effect,
which falls into three groups.

**Confined to the compilation.** The effect ends when the compiler exits;
no artifact records whether the flag was on. `semantic-diagnostics` and
`diagnostic-givens` change only what is printed; `inline-source-maps`
changes only the debug attribute described above; `given-prefixes` only
rejects code (a leak of an opaque type's representation) that vanilla
accepts; `isolated-macros` changes only which class loader a macro's
dependencies are resolved through while it expands. Each module chooses
these freely.

**Recorded in the module's own artifacts, but complete there.**
`spreadable-varargs` changes how a
splice or a sequence pattern is typed at its use site, `gatherable-varargs` how the body of a
method receives its repeated parameters, and `gatherable-patterns` how a
sequence pattern binds the rest of a sequence; the result is pickled into that
module's TASTy like any other typed tree, and a consumer needs the library
types (`scala.Spreadable`, `scala.Gatherable`), not the
flag. Inline methods
are no exception: a splice inside an inlined body is never re-typed at the
expansion site, so what a consumer expands is what the defining module
compiled.

[`deterministic`](deterministic/deterministic.md) belongs here too. It changes
no program's meaning, only the order in which some things are written — the
forwarders of a wildcard export, the members of a by-name implicit dictionary,
the entries of a jar — and the paths of sources read from TASTy. The members
are the same members, so a consumer compiled without the flag, or by vanilla,
links against the module as before.

So does [`recorded-options`](tastyoptions/tastyoptions.md). It adds a section,
`ProscalaOptions`, to the module's TASTy, naming the options a recompilation
from it needs. Sections are found by name, so vanilla, which never asks for
this one, reads the file as it reads one without it; the trees, and the
classfiles, are unchanged.

**Shared with every module that reads the TASTy.** Under capture checking,
`pure-iarrays`, `opaque-mutability`, `frozen-pure`, `union-captures`,
`unboxed-pure-types`, `alias-captures`, `retains-bounds` and `retains-skolems` change the capture
sets the checker *infers* and pickles — and a capture-checked consumer does
not take those sets on trust: it re-derives capture information for the
types it reads, applying its own rules. A consumer with `union-captures` off
reading a module compiled with it on sees `Unset | Array[Byte]` classified
differently from the annotations the producer wrote against it, and reports
errors the producer never saw; the converse combination lets the consumer
accept what the producer would have rejected. The rule is therefore: **enable
these eight identically in every capture-checked module that shares TASTy**,
and treat changing them like changing the compiler version — recompile the
whole dependency chain. A module compiled without capture checking is
unaffected in both directions, since none of the eight does anything there.

## New library types

[spreadable](spreadable/spreadable.md) adds `scala.Spreadable`
(`@experimental`) to the supplementary library described below. At a splice site the feature
either casts (when the instance's representation is already the underlying
`Seq`/`Array` — zero cost, bytecode identical to a hand-written boundary
cast) or calls the instance's `spread` method. Both forms are ordinary
bytecode running on an ordinary JVM. The dependency is the library:
defining or using a `Spreadable` instance puts `scala.Spreadable` in your
TASTy (and, for the instance, your classfiles), so compiling against such
an artifact — including expanding an inline method containing a backed
splice — and running it require that class on the classpath. Source using
the feature does not compile under vanilla Scala.

[gatherable](gatherable/gatherable.md) adds `scala.Gatherable`
(`@experimental`) to the same library. A method with a repeated parameter
compiled under `-Zgatherable-varargs` calls `scala.Gatherable.gather` on
entry, so its classfiles — and, for an inline method, the code its callers
expand — need that class on the classpath. Its signature is exactly what
upstream produces: a caller, with or without the flag, on Proscala or on
vanilla Scala, compiles and links against it unchanged.

[spreadable-patterns](spreadable-patterns/spreadable-patterns.md) and
[gatherable-patterns](gatherable-patterns/gatherable-patterns.md) add nothing
to the library. A pattern elaborated by either holds its conversion in its
tree — a cast or a call of `spread`, a call of `scala.Gatherable.gather` — so
the body of an inline method compiled with the flag does the same wherever it
is inlined, whatever flags that code is compiled with, and needs the class it
calls on the classpath there. Neither form is one a compiler without these
patches expects in a pattern it reads from TASTy: share an inline method with
such a pattern in its body only with code compiled by a Proscala which has
them.

[bareany](bareany/bareany.md) adds the object `scala.Universal`
(`@experimental`) to the same library. Its methods are all inline, and each
expands to the call on `java.lang.Object` it stands for, so code which uses it
has no reference to it once compiled: only compiling such code needs the class
on the classpath. `-Zbare-any` itself changes which programs are accepted, not
what is generated for them, and nothing that is pickled.

[bareany-equality](bareany-equality/bareany-equality.md) adds `equal` to that
object, which the compiler replaces with the comparison itself where it is
called, and `hashCode` and `hash`, which are inline as the others are.
`-Zbare-equality` changes which programs are accepted, and which method a `==`
or `!=` in source calls; nothing that is pickled differs but for that call.

[bareany-equality-patterns](bareany-equality-patterns/bareany-equality-patterns.md)
changes what a match on a stable identifier does when it runs, under
`-Zbare-patterns`. No signature that is pickled differs. The body of an inline
method which was compiled with the flag carries the comparison in its pattern,
and makes it wherever it is inlined, whatever flags that code is compiled
with; one compiled without the flag is matched by `equals` wherever it is
inlined.

[bareany-string](bareany-string/bareany-string.md) adds the object
`scala.Primitive` (`@experimental`) to the same library, with an inline
method for each member of `String`, so that code which uses it has no
reference to it once compiled. `-Zbare-string` changes which programs are
accepted, and which method a selection on a `String`, or an interpolated
string `s"..."`, `raw"..."` or `f"..."`, calls: an extension method which is
in scope, where there is one of the name. Nothing that is
pickled differs but for that call. The body of an inline method calls what it
called where it was compiled, wherever it is inlined.

[bareany-string-primitives](bareany-string-primitives/bareany-string-primitives.md)
adds the operations of the primitive classes to that object, each of which
the compiler replaces with the operation itself where it is called, so that
no reference to the object is left. `-Zbare-primitives` changes which programs
are accepted, and which method an operator on a primitive value calls;
nothing that is pickled differs but for that call.

Those classes do not live in Proscala's `scala3-library`. The fork's four
standard-library additions — `scala.Spreadable`,
`scala.Gatherable`, `scala.caps.SharedUnscoped` and
`scala.annotation.internal.diagnostic` — are
built from `library-proscala/src`
into a **supplementary jar**, `proscala-library_3` (and `proscala-library_sjs1_3`
for Scala.js, `proscala-library_native0.5_3` for Scala Native), so the `scala-library` and `scalajs-scalalib` jars Proscala
ships are byte-identical to what upstream builds from the same sources. A
consumer therefore needs only the small additive jar beside whichever
`scala3-library` it already has — vanilla's included, since split packages are
harmless on the classpath — and a vanilla compiler reading such TASTy resolves
the classes from it like any other library. Proscala's compiler looks those
classes up by name and runs without the jar; the features simply never engage.

## New platforms

[wasm](wasm/wasm.md) and [wasm-witcall](wasm-witcall/wasm-witcall.md)
target the WebAssembly Component Model through the Scala.js toolchain.
These are best understood as a new target rather than a change to an
existing one: JVM artifacts are never involved, and Scala.js code free of
WIT annotations is compiled exactly as before. Code that does use
`scala.scalajs.wit.*` needs the whole vendored toolchain — the
WIT-extended Scala.js IR and the scala-wasm runtime — and its `.sjsir` is
not consumable by a stock Scala.js linker. Since the output is a WASM
component, "consumable by vanilla Scala" is not the relevant question;
conformance to the Component Model is.

## Where the compilers disagree

The honest list: every known case where Proscala's behaviour differs for
code a vanilla compiler accepts.

- **[givenprefix](givenprefix/givenprefix.md)** (`-Zgiven-prefixes`) rejects code
  that reads an opaque type's representation through an extension method
  from a top-level given — a leak of the package object's privileged view
  that upstream already fixed for direct selections (the #18097 family)
  but not for implicit search. Code affected was depending on the leak;
  the fix is a candidate for upstreaming. This is the main case where
  question 1's "yes" needs the qualifier.
- **[iarraypure-mutalias](iarraypure-mutalias/iarraypure-mutalias.md)**
  (`-Zopaque-mutability`, capture checking with `-Ycc-new`) rejects mutation through an
  opaque alias over a mutable type — closing a soundness hole. Code that
  treats such an alias as immutable-by-convention must accept read-only
  tracking or change representation.
- **[givencache](givencache/givencache.md)**: when capture checking is
  enabled anywhere in a run, the `UncacheGivenAliases` optimization is
  skipped run-wide, so a given alias remains a `lazy val` (field plus
  accessor) where vanilla demotes it to a `def` — different bytecode and a
  different pickled member for code that compiles under both. Semantics
  are unchanged on the JVM; the feature doc records one Scala.js linker
  interaction (a field initialized before the super constructor call).
  [splicealias](splicealias/splicealias.md) is run-scoped the same way for
  quote type binders. Neither affects runs that never enable cc.
- **[proxyskolem](proxyskolem/proxyskolem.md)** (cc units only) keeps the
  pre-3.9.0-RC5 widened type for inline argument proxies, deliberately
  giving up upstream's more precise dependent-inline results under capture
  checking until the interaction is fixed properly.
- **[macroloader](macroloader/macroloader.md)** (`-Zisolated-macros`) resolves
  a macro's classes from the compilation classpath rather than the compiler's
  own class loader, so a macro can no longer reach a class that is only on the
  compiler's classpath (jline, guava, `xsbti`, …) without declaring it. Vanilla
  lets such a macro expand by accident of what the compiler happens to bundle.
- **[modulepath](modulepath/modulepath.md)** gives a module's inline
  accessor a `TermRef` result where vanilla 3.10 pickles a `TypeRef`; the
  two erase identically, so classfiles agree and only the pickled
  signature differs (matching what vanilla 3.9 pickles).

## Practical guidance

**Publishing a library.** If your artifact's API and TASTy mention no
Proscala-only library type and you don't compile with capture checking,
your output is indistinguishable from vanilla output: consumers on vanilla
Scala notice nothing, and you can switch compilers in either direction at
any release. Using `Spreadable` (or the searchdiag annotation on a public
given) makes the supplementary `proscala-library` jar a compile-time
dependency of your consumers; `Spreadable` instances make it a runtime one.

**Mixing compilers in one build.** Safe wherever the boundary artifacts
satisfy the rule above. The compilers agree on TASTy version, so neither
rejects the other's files on version grounds.

**Mixing flags in one build.** Vary the confined and module-complete `-Z`
flags per module as you like; keep the eight capture-set flags identical
across every capture-checked module that shares TASTy (see "The `-Z`
flags").

**Runtime.** Nothing in the fork requires a special JVM. The only runtime
requirement any feature introduces is `proscala-library` on the classpath
where `Spreadable` instances are loaded, and the scala-wasm runtime for the
WASM target.

**Debugging.** With `-Zinline-source-maps`, prefer a JSR-45-aware debugger; expect raw
stack traces through inlined code to show synthetic line numbers.
