# `-Z`: enable Proscala's optional behaviours by name

Adds a family of compiler settings, `-Z<name>`, through which a build enables
each of the fork's opt-in behaviours by name — `-Zbare-any`,
`-Zunion-captures` — in the style of upstream's `-X` and `-Y` options; where a
name is not given, the compiler runs upstream's code at every site the
corresponding patch touches. A bare `-Z` prints the synopsis of the names, as
`-X` and `-Y` do for theirs, and an unknown name is reported as a bad option,
as an unknown `-X` option is.

## Context

Proscala's patches fall into two groups. Most are fixes for a crash, a hang or
a spurious error: for code that compiled before they change nothing, and for
code that did not there is no "upstream behaviour" worth selecting, so they are
always on. The rest change what the compiler *produces* for code it already
accepted — the inferred capture sets pickled into TASTy, the type of a
literal, the classfile's debug attributes — or reject code upstream accepts. A
Soundness module needs only a few of those, and the fewer it enables, the more
of its compilation is the standard compiler's and the more its artifacts can
be trusted to match vanilla output. [compatibility.md](../compatibility.md)
assesses the consequences of each.

Before this change two such features already had flags of their own
(`-Xsemantic-diagnostics`, `-Xjsr45`) and the others were unconditional.

## The setting

The `-Z` settings form a new `ProscalaSetting` category (prefix letter `Z`,
alongside upstream's `X`, `Y`, `W` and `V`): one boolean setting per feature,
declared in a loop over a single registry, `dotty.tools.dotc.config.Proscala`,
plus the bare `-Z` synopsis flag:

```scala
object Proscala:
  enum Feature(val name: String, val patch: String, val help: String):
    case SpreadableVarargs extends Feature("spreadable-varargs", "spreadable",
      "Splice any value with a scala.Spreadable instance into a vararg position.")
    ...
  def enabled(feature: Feature)(using Context): Boolean =
    ctx.settings.Zfeature(feature).value
```

```scala
// ScalaSettings.scala, trait ZSettings
val Zhelp: Setting[Boolean] =
  BooleanSetting(ProscalaSetting, "Z", "Print a synopsis of Proscala's optional features.")
val Zfeature: Map[Proscala.Feature, Setting[Boolean]] =
  Proscala.features.map(f => f -> BooleanSetting(ProscalaSetting, "Z" + f.name, f.help)).toMap
```

A gated patch tests its feature at each site it changes, keeping upstream's
code as the other branch:

```scala
// cc/CapturingType.scala, the unioncaps patch
if refs.isAlwaysEmpty && !parent.isAny && !refs.keepAlways
   && !(if config.Proscala.enabled(config.Proscala.UnionCaptures) then hasCapabilityPart(parent)
        else parent.derivesFromCapability)
then parent
```

The names, one per gated patch:

| Setting | Patch | Enables |
| --- | --- | --- |
| `-Zalias-captures` | [aliascap](../aliascap/aliascap.md) | root capabilities stay global in type alias infos |
| `-Zbare-any` | [bareany](../bareany/bareany.md) | `toString`, `equals`, `getClass`, `asInstanceOf`, `eq`, `ne`, `synchronized`, `wait`, `notify`, `notifyAll`, `clone` and `finalize` hidden from selection; `scala.Universal` reaches them; `toString`, `clone` and `finalize` may not be overridden |
| `-Zbare-equality` | [bareany-equality](../bareany-equality/bareany-equality.md) | `==`, `!=`, `hashCode` and `##` hidden from selection, on every type and on the primitive types, and `equals` and `hashCode` not to be overridden, so that `==` is an extension method in scope; `scala.Universal.equal` is the comparison they made |
| `-Zbare-patterns` | [bareany-equality-patterns](../bareany-equality-patterns/bareany-equality-patterns.md) | a stable-identifier pattern matched by the `==` in scope where it is written, in place of `equals` |
| `-Zbare-primitives` | [bareany-string-primitives](../bareany-string-primitives/bareany-string-primitives.md) | the methods of the eight primitive classes hidden from selection, but for equality and `Boolean`'s conjunction, disjunction and negation, with the extension methods and conversions which stand in for them; `scala.Primitive` has the operations |
| `-Zbare-string` | [bareany-string](../bareany-string/bareany-string.md) | the methods of `String` and `StringContext`'s interpolators `s`, `raw` and `f` hidden from selection, with `Predef`'s views of a `String` as a collection of characters, so that each name is an extension method in scope; `scala.Primitive` reaches them |
| `-Zbolt-codes` | [boltcodes](../boltcodes/boltcodes.md) | every error and warning labelled with its bolt code |
| `-Zcheck-inlined-closures` | [inlinedclosures](../inlinedclosures/inlinedclosures.md) | bodies of closures inlined from compiled code capture-checked |
| `-Zdeclared-cases` | [declaredcases](../declaredcases/declaredcases.md) | a match checked for exhaustivity against the cases a type's companion declares |
| `-Zdeterministic` | [deterministic](../deterministic/deterministic.md) | output independent of source order, working directory and other compilations in the JVM |
| `-Zdiagnostic-givens` | [searchdiag](../searchdiag/searchdiag.md) | an `@internal.diagnostic` given's errors become the search-failure message |
| `-Zdistinct-unions` | [distinctunion](../distinctunion/distinctunion.md) | a warning where a union is formed of types which cannot be told apart |
| `-Zexplanation-givens` | [searchdiag-explanation](../searchdiag-explanation/searchdiag-explanation.md) | an `@internal.explanation` given is no candidate, and is expanded only for a failed search's message |
| `-Zfrozen-pure` | [frozenpure](../frozenpure/frozenpure.md) | a stateful type with an explicit empty capture set classified as pure |
| `-Zgatherable-patterns` | [gatherable-patterns](../gatherable-patterns/gatherable-patterns.md) | the rest of a sequence pattern bound through a `Gatherable` instance |
| `-Zgatherable-varargs` | [gatherable](../gatherable/gatherable.md) | repeated parameters received through a `Gatherable` instance |
| `-Zgiven-prefixes` | [givenprefix](../givenprefix/givenprefix.md) | package-object prefixes sealed on implicit candidates |
| `-Zhuge-methods` | [hugemethods](../hugemethods/hugemethods.md) | a warning for each method whose bytecode is too long for HotSpot to compile |
| `-Zinline-source-maps` | [smap](../smap/smap.md) | JSR-45 SMAP attributes for inlined code |
| `-Zisolated-macros` | [macroloader](../macroloader/macroloader.md) | a macro's classes resolved from the compilation classpath, not the compiler's host |
| `-Zopaque-mutability` | [iarraypure-mutalias](../iarraypure-mutalias/iarraypure-mutalias.md) | opaque aliases over mutable types classified as mutable |
| `-Zpure-iarrays` | [iarraypure](../iarraypure/iarraypure.md) | `IArray` treated as pure |
| `-Zrecorded-options` | [tastyoptions](../tastyoptions/tastyoptions.md) | the options a recompilation from TASTy needs recorded in a TASTy section of their own |
| `-Zretains-bounds` | [retainbounds](../retainbounds/retainbounds.md) | `TypeBounds` in `@retains` approximated by the top capability |
| `-Zretains-skolems` | [skolemcap](../skolemcap/skolemcap.md) | skolems in `@retains` widened to the top capability |
| `-Zsemantic-diagnostics` | [semdiag](../semdiag/semdiag.md) | XML diagnostics with TASTy-encoded types |
| `-Zspreadable-varargs` | [spreadable](../spreadable/spreadable.md), [spreadable-patterns](../spreadable-patterns/spreadable-patterns.md) | `Spreadable` values spliced into vararg positions, and matched as sequences where an `unapplySeq` answers one |
| `-Zunboxed-pure-types` | [unboxedpure](../unboxedpure/unboxedpure.md) | no boxing of pure types with vacuous capture sets |
| `-Zunion-captures` | [unioncaps](../unioncaps/unioncaps.md) | capture information classified and preserved on unions |

## The stream base

The registry is the one file several patches would otherwise all edit, and
concurrent edits to one region are exactly what makes patches conflict with
one another. So `-Z` is not a patch: it is the **stream base**, `zflags`,
always the first of the patches and so beneath every other. It has no
row in [the feature index](../README.md) and is not counted as one of a
stream's patches. Adding a gated patch means one edit to the registry in
`zflags` and the gate in the patch itself; a patch that needs no flag simply
never mentions the base.

The cost of a gate is that a patch now carries upstream's code as its
else-branch, so when upstream edits those lines the patch conflicts on an
upstream bump where a one-line replacement would have merged. That is why only patches whose
off state is a meaningful choice are gated; the always-on fixes are left as
plain replacements.

## Choosing flags for a module

Enable the features a module's source needs (`spreadable-varargs` where it
splices a value which is not a `Seq`, say) and, for a capture-checked module, the
capture-set features consistently across every module that shares TASTy: the
flags in the `pure-iarrays` to `union-captures` group change the capture
annotations pickled into a module's artifacts, and a downstream module reading
them with the flag off applies different rules to the same types. See
[compatibility.md](../compatibility.md) for the rule and its consequences.
