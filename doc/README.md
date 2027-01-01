# Feature documentation

The categories these features fall into, and the policy governing what
Proscala accepts, are described in [philosophy.md](philosophy.md); the
consequences of each for source and artifact compatibility are assessed in
[compatibility.md](compatibility.md).

One subdirectory per feature. Each `doc/<feature>/` contains the feature's
documentation (`<feature>.md`) and, for bug fixes, a `repro/` directory with a
minimal reproduction — either standalone source files with a `README.md`
giving the compiler flags and expected failure, or a `FIXME.md` where no
self-contained reproduction is known yet. The same documentation applies to
every stream that carries the feature; where streams genuinely differ, the
directory carries a clearly named variant file (none at present).

The `Streams` column says which release streams carry each patch — what the
patch's bounds (`patches/<patch>/meta`) give at each stream's pinned upstream
commit; the two must agree. The build is **not** a patch — it
lives on `main` and is overlaid into a generated tree at build time, so it has no
patch file and no row below — but it is documented alongside the features, in
[make/make.md](make/make.md). The **`-Z` setting**, through which the features in
the `Flag` column are enabled by name, is likewise not a patch: it is the stream
base, `zflags`, first of the patches and beneath every other, documented in
[zflags/zflags.md](zflags/zflags.md). A feature
whose `Flag` is "always on" runs unconditionally. [boundscap](boundscap/boundscap.md)
likewise has no row: it applied only to the 3.8 stream, retired in August 2026, and
its analysis and reproduction are kept as a record.
[picklesource](picklesource/picklesource.md) is retired too: it applied only to
the 3.10 stream, and upstream #26900 (in the base since August 2026) fixes the
same assertion at its source.
[localroots](localroots/localroots.md) also has no row: it documents an upstream
3.10 capture-checking behaviour (memoized local roots failing the second inline
expansion in a unit) that the fork deliberately does **not** patch — every
affected Soundness site was fixed honestly at source — kept with its two
reproductions so the diagnostic is recognisable when it next appears.
[permitlazy](permitlazy/permitlazy.md) and
[nullreceiver](nullreceiver/nullreceiver.md) left the 3.10 stream in October
2026, when upstream `main` fixed both at source (#27129 and #27094); they
remain on 3.9 until `lts-3.9` backports those fixes.

| Feature | Description | Streams | Kind | Repro | Flag |
| ------- | ----------- | ------- | ---- | ----- | ---- |
| [accessorcap](accessorcap/accessorcap.md) | Do not charge a consumed value for an accessor's capability made elsewhere | 3.10 | bug fix | yes | always on |
| [adaptpath](adaptpath/adaptpath.md) | Keep a reference whose intersection type needed no box adaptation | 3.10 | bug fix | yes | always on |
| [aliascap](aliascap/aliascap.md) | Keep root capabilities global in type alias infos | 3.9, 3.10 | bug fix | yes | `-Zalias-captures` |
| [aliaspath](aliaspath/aliaspath.md) | Keep the path of a boxed argument which is named only in the aliases of type members | 3.10 | bug fix | yes | always on |
| [aliasrun](aliasrun/aliasrun.md) | Follow an alias in the run a lazy reference is forced in | 3.10 | bug fix | yes | always on |
| [anonascribe](anonascribe/anonascribe.md) | Treat an anonymous class instance's ascription as inferred | 3.10 | bug fix | yes | always on |
| [anonrecheck](anonrecheck/anonrecheck.md) | Leave a class a specialized trait's members were kept out of unchecked for them | — | bug fix | yes | always on |
| [anonspec](anonspec/anonspec.md) | Treat non-specialized anonymous-class parents as such, not as a crash | — | bug fix (crash) | yes | always on |
| [anykindcap](anykindcap/anykindcap.md) | Do not constrain type arguments by an `AnyKind` bound's capture set | 3.10 | bug fix | yes (2: `repro`, `repro2`) | always on |
| [applykind](applykind/applykind.md) | Read an untyped application's kind from its attachment alone | 3.10 | bug fix | yes | always on |
| [arraycapset](arraycapset/arraycapset.md) | Accept a capture set on `Array` in code compiled without separation checking | 3.10 | bug fix | yes | always on |
| [assumeseparate](assumeseparate/assumeseparate.md) | Keep an `unsafeAssumeSeparate` operand's own type | 3.9, 3.10 | bug fix | yes (2: `repro`, `repro-element`) | always on |
| [blockimport](blockimport/blockimport.md) | Recheck a block's result expression in its statements' context | 3.9, 3.10 | bug fix | yes | always on |
| [blocktypeapply](blocktypeapply/blocktypeapply.md) | Apply type arguments to a lifted application's expression, not its block | 3.9 | bug fix (crash) | yes | always on |
| [boltcodes](boltcodes/boltcodes.md) | `-Zbolt-codes`: every error and warning labelled with its bolt code | 3.9, 3.10 | feature | yes | `-Zbolt-codes` |
| [boolunapply](boolunapply/boolunapply.md) | Keep Boolean results of nullary case-class unapplies under capture checking | — | bug fix | yes | always on |
| [boxcycle](boxcycle/boxcycle.md) | Guard against cyclic types in `boxDeeply` | 3.9, 3.10 | bug fix (crash) | FIXME | always on |
| [castbox](castbox/castbox.md) | Box opaque-external type arguments in cast type applications | 3.9 | bug fix | yes | always on |
| [classifiermeet](classifiermeet/classifiermeet.md) | Accept a declared meet of two unrelated classifiers | 3.9, 3.10 | feature | yes | always on |
| [closurerecheck](closurerecheck/closurerecheck.md) | Do not recheck a closure its completer has checked | 3.10 | bug fix | FIXME | always on |
| [ctxresult](ctxresult/ctxresult.md) | Context-result closures level-checked at the method's level | 3.9, 3.10 | bug fix | yes | always on |
| [cyclicctx](cyclicctx/cyclicctx.md) | Render an escaped type error in the context it was raised in | 3.9, 3.10 | bug fix (crash) | FIXME | always on |
| [declaredcases](declaredcases/declaredcases.md) | Check a match on a type for exhaustivity against the cases its companion declares, as a type member `Cases`: values, subtypes and extractors | 3.9, 3.10 | feature | yes | `-Zdeclared-cases` |
| [definefurther](definefurther/definefurther.md) | Treat an endless instantiation as no further definition in `canDefineFurther` | 3.10 | bug fix | yes | always on |
| [dependarg](dependarg/dependarg.md) | Conserve stable argument paths in dependent-application rechecking | 3.9, 3.10 | bug fix | yes | always on |
| [dependbound](dependbound/dependbound.md) | Relate an inferred type argument to a bound naming another type parameter | 3.10 | bug fix | yes (2: `repro`, `repro2`) | always on |
| [depset](depset/depset.md) | Add a mutable IdentitySet to optimize variable dependencies in CC | 3.9 | backport (perf) | yes | always on |
| [derivedparam](derivedparam/derivedparam.md) | Instantiate a result which names a parameter as a derived capability or a path, whatever the order of the sources | 3.9, 3.10 | bug fix (unsoundness) | yes | always on |
| [deterministic](deterministic/deterministic.md) | Output which does not depend on the order of the sources, the working directory or other compilations in the JVM | 3.9, 3.10 | feature | yes (4: `repro`, `repro-cwd`, `repro-jar`, `repro-order`) | `-Zdeterministic` |
| [dictcaps](dictcaps/dictcaps.md) | Infer the capture set of recursive-implicit dictionary instances | 3.9, 3.10 | bug fix | yes | always on |
| [distinctunion](distinctunion/distinctunion.md) | Warn where a union is formed of types which cannot be told apart at runtime | 3.9, 3.10 | feature | yes | `-Zdistinct-unions` |
| [expansionerror](expansionerror/expansionerror.md) | Report the errors of an inline extension method's expansion as they are, not as "not a member" | 3.9, 3.10 | bug fix | yes | always on |
| [exportuses](exportuses/exportuses.md) | Do not recheck the escaping uses of an export forwarder | 3.10 | bug fix | yes | always on |
| [fuelslots](fuelslots/fuelslots.md) | Give an uninitialized `ContextBase` the default fuel for recursive operations | 3.10 | bug fix (crash) | yes | always on |
| [givencache](givencache/givencache.md) | Keep given aliases cached when capture checking is enabled | 3.9 | bug fix (crash) | yes | always on |
| [givenprefix](givenprefix/givenprefix.md) | Seal package-object prefixes on implicit candidate references | 3.9, 3.10 | bug fix | yes | `-Zgiven-prefixes` |
| [headercache](headercache/headercache.md) | Empty the compiler's map of magic headers between runs, so a kept compiler does not hold every source it has given a position in | 3.9, 3.10 | bug fix | yes | always on |
| [hugemethods](hugemethods/hugemethods.md) | `-Zhuge-methods`: warn of each method whose bytecode is too long for HotSpot to compile | 3.9, 3.10 | feature | yes | `-Zhuge-methods` |
| [iarraypure](iarraypure/iarraypure.md) | Treat `IArray` as pure under capture checking | 3.9, 3.10 | bug fix | yes | `-Zpure-iarrays` |
| [iarraypure-mutalias](iarraypure-mutalias/iarraypure-mutalias.md) | Classify opaque aliases over mutable types under capture checking | 3.9, 3.10 | bug fix | yes | `-Zopaque-mutability` |
| [frozenpure](frozenpure/frozenpure.md) | Classify a frozen type as pure under capture checking | 3.9, 3.10 | bug fix | yes | `-Zfrozen-pure` |
| [inlinebyname](inlinebyname/inlinebyname.md) | Keep the capture set of an inline by-name parameter read from TASTy | 3.10 | bug fix | yes | always on |
| [exportresult](exportresult/exportresult.md) | Do not compare an export forwarder's body with its result type | 3.10 | bug fix | yes | always on |
| [quotecaps](quotecaps/quotecaps.md) | Give a quote's type capture set variables | 3.10 | bug fix | yes | always on |
| [closureparams](closureparams/closureparams.md) | Relate a closure's parameter types to those expected before its body | 3.10 | bug fix | yes | always on |
| [selfcycle](selfcycle/selfcycle.md) | Map the self type of a class which was not capture checked when it is asked for, so capture checking does not fail with a cyclic reference on a class which is a base class of its own self type | 3.9, 3.10 | bug fix (crash) | yes | always on |
| [selfref](selfref/selfref.md) | Keep the path of a parameterless method which returns a reference | 3.10 | bug fix | yes | always on |
| [javaobject](javaobject/javaobject.md) | Keep Java's `Object` free of a capture set variable in an inferred type | 3.10 | bug fix | yes | always on |
| [javaenumctor](javaenumctor/javaenumctor.md) | Give java.lang.Enum its no-argument constructor whichever root loads it | 3.9, 3.10 | bug fix | yes | always on |
| [jsmulticatch](jsmulticatch/jsmulticatch.md) | Test each class of a caught union in the Scala.js back end, not their erased join | 3.10 | bug fix (miscompilation) | yes | always on |
| [implicitparts](implicitparts/implicitparts.md) | Do not assert on an open type parameter reached through a term's info | 3.10 | bug fix (crash) | yes | always on |
| [inferredmeet](inferredmeet/inferredmeet.md) | Pull the capture sets out of the intersection type of an instance or closure parameter | 3.10 | bug fix | yes | always on |
| [inertcache](inertcache/inertcache.md) | Cache inert types in capture-checking Setup | 3.9 | bug fix (hang) | yes | always on |
| [inlinedclosures](inlinedclosures/inlinedclosures.md) | Capture-check closures inlined from compiled code | 3.9 | bug fix | yes | `-Zcheck-inlined-closures` |
| [inlineaccessor](inlineaccessor/inlineaccessor.md) | Do not let an inline accessor hide the instance it reads | — | bug fix | yes | always on |
| [inlinecomplete](inlinecomplete/inlinecomplete.md) | Do not recheck a definition inside an inline method when its info is forced | 3.10 | bug fix | FIXME | always on |
| [inlinetraitimport](inlinetraitimport/inlinetraitimport.md) | Leave an inline trait's imports out of the classes which extend it | 3.10 | bug fix (crash) | yes | always on |
| [inlinetraitprune](inlinetraitprune/inlinetraitprune.md) | Make an inline trait's members deferred whichever unit asks first | — | bug fix | yes | always on |
| [inlinetraittrace](inlinetraittrace/inlinetraittrace.md) | Give the inline calls expanded in an inline trait's child their call traces | 3.10 | bug fix (crash) | yes | always on |
| [inlineupdate](inlineupdate/inlineupdate.md) | Propagate update classification to inline accessors | 3.9, 3.10 | bug fix | yes | always on |
| [integratemap](integratemap/integratemap.md) | Evaluate IntegrateMap symbols in the spliced run context | 3.10 | bug fix (crash) | yes | always on |
| [interactiverun](interactiverun/interactiverun.md) | Let `InteractiveDriver` be extended with a compiler of its own, a run of it be cancelled from another thread, and a run say whether it finished, was cancelled or failed | 3.9, 3.10 | feature | yes | always on |
| [keepreader](keepreader/keepreader.md) | Keep a capture set read-only where a capturing type is formed over it again | 3.9 | bug fix | yes | always on |
| [lazycycle](lazycycle/lazycycle.md) | Guard against cyclic LazyRef graphs in capture-checking Setup | 3.9 | bug fix (crash) | FIXME (not triggered by current Soundness) | always on |
| [macroalias](macroalias/macroalias.md) | Strip ordinary aliases when the macro-expansion check reveals opaques | — | bug fix | yes | always on |
| [macroloader](macroloader/macroloader.md) | Resolve a macro's classes from the compilation classpath, not the compiler's host | 3.9, 3.10 | bug fix | yes | `-Zisolated-macros` |
| [macrosingleton](macrosingleton/macrosingleton.md) | Reveal an opaque type behind a singleton in the macro-expansion check | 3.10 | bug fix | yes | always on |
| [matchopaque](matchopaque/matchopaque.md) | Follow aliases in an inline call's arguments before exposing opaque types | 3.9, 3.10 | bug fix | yes (2: `repro`, `repro2`) | always on |
| [modulepath](modulepath/modulepath.md) | Give an inline accessor for a module the module's `TermRef` | — | bug fix | yes | always on |
| [movestatics](movestatics/movestatics.md) | Test a symbol's owner before its annotations in `MoveStatics` | 3.9, 3.10 | bug fix (crash) | FIXME | always on |
| [nullreceiver](nullreceiver/nullreceiver.md) | Widen bottom-typed call receivers to Object in the backend | 3.9 | bug fix (crash) | yes | always on |
| [opaqueself](opaqueself/opaqueself.md) | Keep the implied capture set out of an opaque alias seen in its scope | 3.9, 3.10 | bug fix | yes | always on |
| [outlineparse](outlineparse/outlineparse.md) | Keep a source with `T^{}`, `T^{a, b}` or `A with B` in a signature on the logical source path, and warn of the sources which could not be outlined | 3.9, 3.10 | bug fix | yes | always on |
| [overridevars](overridevars/overridevars.md) | Unify the capture variables of an overriding method's parameters | 3.9, 3.10 | bug fix | yes (2: `repro`, `repro-sam`) | always on |
| [parenarrow](parenarrow/parenarrow.md) | Forget a parenthesized type's elements once it is not a parameter list | 3.9 | bug fix (crash) | yes | always on |
| [permitlazy](permitlazy/permitlazy.md) | Lazy resolution of permitted subclasses in classfile parsing | 3.9 | bug fix | yes | always on |
| [proxycap](proxycap/proxycap.md) | Capture-check inline argument proxies within their parameters' bounds | 3.10 | bug fix | yes | always on |
| [proxycap-opaquearg](proxycap-opaquearg/proxycap-opaquearg.md) | Check a closure argument of an inline call inside the cast to its opaque proxies | 3.10 | bug fix | yes | always on |
| [proxyskolem](proxyskolem/proxyskolem.md) | No unreadable skolems from inline argument proxies under capture checking | 3.9, 3.10 | bug fix | yes (4: `repro`, `repro2`, `repro-given`, `repro-alias`) | always on |
| [proxywrite](proxywrite/proxywrite.md) | Let the reference decide whether an intersection with it may be written through | 3.10 | bug fix | yes | always on |
| [prunecomplete](prunecomplete/prunecomplete.md) | Do not force completion when filtering prunable inline methods | — | bug fix (crash) | yes | always on |
| [quotedthis](quotedthis/quotedthis.md) | Let quoted code refer to the members a class defined in the quote inherits | 3.9, 3.10 | bug fix (crash) | yes | always on |
| [quoteunshare](quoteunshare/quoteunshare.md) | Do not share type trees between the expansions of a quote | — | bug fix | yes | always on |
| [readonlyadapt](readonlyadapt/readonlyadapt.md) | Keep the type arguments a read-only adaptation does not improve | 3.9 | bug fix (crash) | yes | always on |
| [refinealias](refinealias/refinealias.md) | Drop the implied capture set from a type alias in a refinement | 3.10 | bug fix | yes | always on |
| [refinedsingleton](refinedsingleton/refinedsingleton.md) | Check a refinement against the tracked value itself, not its widened type | 3.9, 3.10 | bug fix | yes | always on |
| [retainbounds](retainbounds/retainbounds.md) | Sanitize `TypeBounds` in `@retains` arguments to the top capability | 3.9, 3.10 | bug fix | yes | `-Zretains-bounds` |
| [returnavoid](returnavoid/returnavoid.md) | Avoid only pattern-bound term symbols in rechecked returns | 3.9 | bug fix | yes | always on |
| [rootclassify](rootclassify/rootclassify.md) | Give a differently-classified fresh capability its own root | 3.9 | bug fix | yes | always on |
| [runsleft](runsleft/runsleft.md) | Refuse the run after the last a compiler can number with an error which says so, and let a compiler and an `InteractiveDriver` say how many runs are left | 3.9, 3.10 | bug fix (crash) | yes | always on |
| [sambox](sambox/sambox.md) | Capability-implied captures on SAM anonymous-class type members | 3.9, 3.10 | bug fix | yes | always on |
| [samcheck](samcheck/samcheck.md) | Capture-check a lambda for a single-abstract-method trait as the anonymous class it stands for | 3.9 | bug fix | yes | `-Zcheck-sam-closures` |
| [samstateful](samstateful/samstateful.md) | Read-only views of constant method-result capture sets | 3.9 | bug fix | yes | always on |
| [searchdiag](searchdiag/searchdiag.md) | Preserve an `@internal.diagnostic` candidate's errors as the search-failure message | 3.9, 3.10 | feature | yes | `-Zdiagnostic-givens` |
| [semdiag](semdiag/semdiag.md) | `-Zsemantic-diagnostics`: XML error output with TASTy-encoded types | 3.9, 3.10 | feature | yes (3: `repro`, `repro-recursion`, `repro-reporter`) | `-Zsemantic-diagnostics` |
| [sharedunscoped](sharedunscoped/sharedunscoped.md) | A shared, level-exempt classifier: `caps.SharedUnscoped` | 3.9, 3.10 | feature | yes | always on |
| [skolemcap](skolemcap/skolemcap.md) | Widen skolems in retains sets to the top capability | 3.9, 3.10 | bug fix | yes | `-Zretains-skolems` |
| [smap](smap/smap.md) | `-Zinline-source-maps`: JSR-45 SMAP attributes mapping inlined code to its source files | 3.9, 3.10 | feature | yes | `-Zinline-source-maps` |
| [specforward](specforward/specforward.md) | Leave a specialized call in an inline body to be expanded where the body goes | 3.10 | bug fix | yes | always on |
| [speclocal](speclocal/speclocal.md) | Inline the traits of a class which a specialized method call brings with it | 3.10 | bug fix | yes | always on |
| [specparams](specparams/specparams.md) | Know a specialized trait's type parameters by symbol when substituting them | 3.10 | bug fix | yes | always on |
| [specreuse](specreuse/specreuse.md) | Use the specialization of a trait which the classpath already has | 3.10 | bug fix | yes | always on |
| [specsource](specsource/specsource.md) | Place a generated specialization in the file of the trait it specializes | 3.10 | bug fix | yes | always on |
| [specsuper](specsuper/specsuper.md) | Keep the class a specialized trait extends as its specializations' superclass | 3.10 | bug fix | yes | always on |
| [splicealias](splicealias/splicealias.md) | Give spliced type binders their spliced type as info | 3.9 | bug fix | yes | always on |
| [splicesingleton](splicesingleton/splicesingleton.md) | Keep an adapted singleton from being widened again under capture checking | 3.9 | bug fix | yes | always on |
| [stagingplugin](stagingplugin/stagingplugin.md) | Let a compiler plugin whose phase is ordered against `posttyper` or `pickler` run on a staged quote | 3.9, 3.10 | bug fix (crash) | yes | always on |
| [structuralarg](structuralarg/structuralarg.md) | Do not crash on a structural call whose argument has no class | 3.10 | bug fix (crash) | yes | always on |
| [spreadable](spreadable/spreadable.md) | Splice any type with a `Spreadable` instance into a vararg position | 3.9, 3.10 | feature | yes (3: `repro`, `repro-cc`, `repro-literal`) | `-Zspreadable-varargs` |
| [spreadable-patterns](spreadable-patterns/spreadable-patterns.md) | Match a `Spreadable` result of `unapplySeq` as a sequence | 3.9, 3.10 | feature | yes | with [spreadable](spreadable/spreadable.md), `-Zspreadable-varargs` |
| [gatherable](gatherable/gatherable.md) | Receive repeated parameters as the type a `Gatherable` instance names | 3.9, 3.10 | feature | yes | `-Zgatherable-varargs` |
| [gatherable-patterns](gatherable-patterns/gatherable-patterns.md) | Bind the rest of a sequence pattern through a `Gatherable` instance | 3.9, 3.10 | feature | yes (2: `repro`, `repro2`) | `-Zgatherable-patterns` |
| [bindscrutinee](bindscrutinee/bindscrutinee.md) | Give a variable bound through a `TypeTest` the scrutinee's type too | 3.10 | feature | yes | `-Zscrutinee-binders` |
| [refinedtest](refinedtest/refinedtest.md) | Consult a given `TypeTest` for a pattern whose type is a refinement | 3.10 | feature | yes | `-Zrefined-type-tests` |
| [spliceviews](spliceviews/spliceviews.md) | Let a macro's splice convert its parameters and its result | 3.10 | feature | yes | always on |
| [quoteview](quoteview/quoteview.md) | Match a quote pattern against a scrutinee which converts to an `Expr` | 3.10 | feature | yes | always on |
| [searchdiag-explanation](searchdiag-explanation/searchdiag-explanation.md) | Expand an `@internal.explanation` given only to explain a failed search | 3.10 | feature | yes | `-Zexplanation-givens` |
| [bareany](bareany/bareany.md) | Hide the universal members of `Any` and `AnyRef` from selection, but for equality, hashing and type tests, and forbid overriding `toString`, `clone` and `finalize` | 3.9, 3.10 | feature | yes | `-Zbare-any` |
| [bareany-equality](bareany-equality/bareany-equality.md) | Hide `==`, `!=`, `hashCode` and `##` from selection, and forbid overriding `equals` and `hashCode`, so that `==` means an extension method in scope; `Universal.equal` is the comparison they made | 3.9, 3.10 | feature | yes | `-Zbare-equality` |
| [bareany-equality-patterns](bareany-equality-patterns/bareany-equality-patterns.md) | Match a stable-identifier pattern by the `==` in scope where it is written, as `-Zbare-equality` checks it, in place of `equals` | 3.9, 3.10 | feature | yes (2: `repro`, `repro2`) | `-Zbare-patterns` |
| [bareany-string](bareany-string/bareany-string.md) | Hide the members of `String` and `StringContext`'s interpolators `s`, `raw` and `f` from selection, with `Predef`'s views of a `String` as a collection of characters, so that each name means an extension method in scope; `scala.Primitive` reaches them | 3.9, 3.10 | feature | yes | `-Zbare-string` |
| [bareany-string-primitives](bareany-string-primitives/bareany-string-primitives.md) | Hide the members of `Int`, `Long`, `Short`, `Byte`, `Double`, `Float`, `Char` and `Boolean` from selection, but for equality and `Boolean`'s conjunction, disjunction and negation, with the extension methods and conversions which stand in for them; `scala.Primitive` has the operations | 3.9, 3.10 | feature | yes | `-Zbare-primitives` |
| [bynamecapset](bynamecapset/bynamecapset.md) | Make a by-name parameter read from TASTy the function it is checked as | 3.10 | bug fix | yes | always on |
| [capsetuse](capsetuse/capsetuse.md) | Take a capability in a capture set argument for no access through its definition | 3.10 | bug fix | yes | always on |
| [proxyalias](proxyalias/proxyalias.md) | Compare an alias with a stable prefix against a capturing type's parent too | 3.10 | bug fix | yes | always on |
| [samresult](samresult/samresult.md) | Check the body of a SAM closure against a fresh result of the method it implements | 3.10 | bug fix | yes | always on |
| [samcapability](samcapability/samcapability.md) | Find the method a lambda implements beneath the capture set of a capability class's type | 3.10 | bug fix | yes | always on |
| [seqargtype](seqargtype/seqargtype.md) | Take the type tree of a sequence argument for inferred under capture checking | 3.10 | bug fix | yes | always on |
| [gadtcaptures](gadtcaptures/gadtcaptures.md) | Keep capture sets in the GADT approximation of a type | 3.10 | bug fix | yes | always on |
| [andatoms](andatoms/andatoms.md) | Do not take two singleton types which differ for two values in an intersection | 3.9, 3.10 | bug fix | yes | always on |
| [andoperand](andoperand/andoperand.md) | Find an operand of the left-hand intersection before a union on the right is taken apart | 3.9, 3.10 | bug fix (compile time) | yes | always on |
| [macrosummon](macrosummon/macrosummon.md) | Count what a macro finds by implicit search as a use of the import which brought it into scope | 3.9, 3.10 | bug fix (spurious warning) | yes | always on |
| [warmsetup](warmsetup/warmsetup.md) | Have capture checking's `Setup` transform a library symbol which an earlier run of the same compiler, without capture checking, had already taken past it | 3.9, 3.10 | bug fix | yes | always on |
| [warmretains](warmretains/warmretains.md) | Keep the capture sets written in a library method's signature when a run without capture checking is the first to use it | 3.9, 3.10 | bug fix | yes | always on |
| [stalechain](stalechain/stalechain.md) | Do not let a stale symbol keep the denotation of the symbol which replaced it, so a kept `InteractiveDriver` does not hold every version of a source it has typed | 3.9, 3.10 | bug fix | yes | always on |
| [cleanupsource](cleanupsource/cleanupsource.md) | Give an error only to a definition of the source when an `InteractiveDriver` cleans up after a run, so a symbol no source defines, such as `scala.Unit` or the empty package, is not lost for the life of the driver | 3.9, 3.10 | bug fix (crash) | yes (2: `repro`, `repro2`) | always on |
| [replacedsource](replacedsource/replacedsource.md) | Have a version of a source which has been typed again let go of what it holds, so a kept `InteractiveDriver` does not hold every version of two sources which refer to each other | 3.9, 3.10 | bug fix | yes | always on |
| [interactiverun-stoppedrun](interactiverun-stoppedrun/interactiverun-stoppedrun.md) | Put back what a run of an `InteractiveDriver` which did not finish replaced in its packages, so a cancelled run does not give other sources errors they do not have | 3.9, 3.10 | bug fix (spurious error) | yes | always on |
| [staleread](staleread/staleread.md) | Tolerate reading newer denotations from stale run contexts | 3.9 | bug fix (crash) | yes | always on |
| [tastybackquote](tastybackquote/tastybackquote.md) | Mark the stable identifiers of a pattern read from TASTy as backquoted | 3.9, 3.10 | bug fix | yes | always on |
| [tastyattrs](tastyattrs/tastyattrs.md) | Compile a unit read from TASTy with the language settings it was compiled with | 3.9 | bug fix | yes | always on |
| [tastymacro](tastymacro/tastymacro.md) | Do not suspend a unit read from TASTy for a macro with bytecode beside it | 3.9, 3.10 | bug fix | yes | always on |
| [tastynocc](tastynocc/tastynocc.md) | Do not check captures in a run which reads its units from TASTy | 3.9, 3.10 | bug fix | yes | always on |
| [tastyoptions](tastyoptions/tastyoptions.md) | `-Zrecorded-options`: record in TASTy the options a recompilation from it needs, and apply them in a run from TASTy | 3.9, 3.10 | feature | yes (3: `repro`, `repro-mixed`, `repro-nulls`) | `-Zrecorded-options` |
| [tastyplugin](tastyplugin/tastyplugin.md) | Let a compiler plugin whose phase is ordered against `typer` or `posttyper` run on a class compiled from TASTy | 3.9, 3.10 | bug fix (crash) | yes | always on |
| [tastysource](tastysource/tastysource.md) | Compile a unit read from TASTy in the source its trees were written in | 3.9, 3.10 | bug fix | yes | always on |
| [tastystatic](tastystatic/tastystatic.md) | Accept a static field's initialization in a unit recompiled from TASTy for Scala.js | 3.9, 3.10 | bug fix | yes | always on |
| [tastyspecialize](tastyspecialize/tastyspecialize.md) | Mark a unit read from TASTy which uses inline traits as having specializations | 3.10 | bug fix | yes | always on |
| [tastythisprefix](tastythisprefix/tastythisprefix.md) | Recognise the prefix of an inline call by its class, not by type equality | 3.9, 3.10 | bug fix | yes | always on |
| [typetestgiven](typetestgiven/typetestgiven.md) | Know a type pattern tested by a `TypeTest` given with a body: no spurious exhaustivity warning, no crash against a match type | 3.9, 3.10 | bug fix (crash) | yes | always on |
| [unboxedpure](unboxedpure/unboxedpure.md) | Do not box pure types with vacuous or pure-tuple capture sets | 3.9, 3.10 | bug fix | yes | `-Zunboxed-pure-types` |
| [unionatoms](unionatoms/unionatoms.md) | Make a singleton conform to a union containing it under capture checking | 3.9, 3.10 | bug fix | yes | always on |
| [unioncaps](unioncaps/unioncaps.md) | Classify and preserve capture information on union types | 3.10 | bug fix | yes | `-Zunion-captures` |
| [valuebased](valuebased/valuebased.md) | Keep the synthetic `jdk.internal.ValueBased` class valid across runs | — | bug fix (crash) | yes | always on |
| [virtualdir](virtualdir/virtualdir.md) | Backport the `io.virtualDirectory` factory from the 3.10 stream | 3.9 | API backport | yes | always on |
| [wasm](wasm/wasm.md) | WIT / WebAssembly Component Model support | 3.9, 3.10 | feature | yes | always on |
| [wasm-witcall](wasm-witcall/wasm-witcall.md) | `witImportCall`: stub-free WIT imports | 3.9, 3.10 | feature | yes | always on |

Reproductions marked "yes" are extracted verbatim from the feature docs or
from the minimal test files the patches add; they have not been re-verified
against freshly built unpatched/patched compilers from this repository.
