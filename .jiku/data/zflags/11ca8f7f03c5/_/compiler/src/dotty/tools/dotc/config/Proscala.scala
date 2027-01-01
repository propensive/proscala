package dotty.tools.dotc
package config

import core.Contexts.*

/** Proscala's optional behaviours.
 *
 *  Each is a patch on upstream Scala that is enabled by its own flag, `-Z<name>`
 *  (`-Zbare-any`, `-Zunion-captures`), in the style of `-X` and `-Y`;
 *  where a feature is not enabled the compiler runs upstream's code at every
 *  site the patch touches. A bare `-Z` prints the synopsis of the names. The
 *  documentation of each patch lives on Proscala's `main` branch under
 *  `doc/<patch>/`.
 */
object Proscala:

  enum Feature(val name: String, val patch: String, val help: String):
    case AliasCaptures extends Feature("alias-captures", "aliascap",
      "Keep root capabilities global in type alias infos under capture checking.")
    case BareAny extends Feature("bare-any", "bareany",
      "Hide the universal members of Any and AnyRef from selection, but for equality, hashing and type tests, and forbid overriding toString, clone and finalize; scala.Universal reaches the hidden members.")
    case BareEquality extends Feature("bare-equality", "bareany-equality",
      "Hide ==, !=, hashCode and ## from selection, on every type and on the primitive types which define their own, and forbid overriding equals and hashCode, so that == means an extension method which is in scope; scala.Universal.equal is the comparison they made.")
    case BarePatterns extends Feature("bare-patterns", "bareany-equality-patterns",
      "Match a stable-identifier pattern by the == which is in scope where it is written, as -Zbare-equality checks it, in place of equals.")
    case BarePrimitives extends Feature("bare-primitives", "bareany-string-primitives",
      "Hide the members of Int, Long, Short, Byte, Double, Float, Char and Boolean from selection, but for equality and Boolean's &&, || and !, with the conversions of Predef which stand in for them, so that each name means an extension method which is in scope; scala.Primitive has the hidden operations.")
    case BareString extends Feature("bare-string", "bareany-string",
      "Hide the members of String and the interpolators s, raw and f of StringContext from selection, with the conversions of Predef which stand in for String's, so that each name means an extension method which is in scope; scala.Primitive reaches the hidden members.")
    case BoltCodes extends Feature("bolt-codes", "boltcodes",
      "Label every error and warning with its bolt code, as in [↯/p.1.7].")
    case InlinedClosures extends Feature("check-inlined-closures", "inlinedclosures",
      "Capture-check the bodies of closures inlined from compiled code.")
    case SamClosures extends Feature("check-sam-closures", "samcheck",
      "Capture-check a lambda for a single-abstract-method trait as the anonymous class it stands for.")
    case DeclaredCases extends Feature("declared-cases", "declaredcases",
      "Check a match on a type for exhaustivity against the cases its companion declares it to consist of, as its type member Cases.")
    case Deterministic extends Feature("deterministic", "deterministic",
      "Make the output independent of the order of the sources, the working directory and other compilations in the JVM.")
    case DiagnosticGivens extends Feature("diagnostic-givens", "searchdiag",
      "Report an @internal.diagnostic given's own errors as the message of a failed implicit search.")
    case DistinctUnions extends Feature("distinct-unions", "distinctunion",
      "Warn where a union is formed of types whose values cannot be told apart at runtime.")
    case ExplanationGivens extends Feature("explanation-givens", "searchdiag-explanation",
      "Expand an @internal.explanation given only to explain a failed implicit search, never as a candidate in one.")
    case FrozenPure extends Feature("frozen-pure", "frozenpure",
      "Classify a stateful type with an explicit empty capture set as pure under capture checking.")
    case GatherablePatterns extends Feature("gatherable-patterns", "gatherable-patterns",
      "Bind the rest of a sequence pattern, as in rest*, through a scala.Gatherable instance in scope.")
    case GatherableVarargs extends Feature("gatherable-varargs", "gatherable",
      "Give a method body its repeated parameters through a scala.Gatherable instance in scope.")
    case GivenPrefixes extends Feature("given-prefixes", "givenprefix",
      "Seal package-object prefixes on implicit candidates, so a top-level given cannot leak an opaque type's representation.")
    case HugeMethods extends Feature("huge-methods", "hugemethods",
      "Warn of a method whose bytecode is too long for HotSpot to compile.")
    case InlineSourceMaps extends Feature("inline-source-maps", "smap",
      "Emit JSR-45 SourceDebugExtension (SMAP) attributes mapping inlined code back to its source files.")
    case IsolatedMacros extends Feature("isolated-macros", "macroloader",
      "Resolve a macro's classes from the compilation classpath, sharing only scala.* and dotty.* with the compiler's own class loader.")
    case OpaqueMutability extends Feature("opaque-mutability", "iarraypure-mutalias",
      "Classify opaque aliases over mutable types as mutable under capture checking.")
    case PureIArrays extends Feature("pure-iarrays", "iarraypure",
      "Treat IArray as pure under capture checking.")
    case RefinedTypeTests extends Feature("refined-type-tests", "refinedtest",
      "Consult a given TypeTest for a type pattern whose type is a refinement.")
    case RecordedOptions extends Feature("recorded-options", "tastyoptions",
      "Record in TASTy the options a recompilation from it needs to generate the same code.")
    case RetainsBounds extends Feature("retains-bounds", "retainbounds",
      "Approximate TypeBounds in @retains arguments by the top capability.")
    case RetainsSkolems extends Feature("retains-skolems", "skolemcap",
      "Widen skolems in @retains sets to the top capability.")
    case ScrutineeBinders extends Feature("scrutinee-binders", "bindscrutinee",
      "Give a variable bound to a pattern tested by a TypeTest the scrutinee's type as well as the tested one.")
    case SemanticDiagnostics extends Feature("semantic-diagnostics", "semdiag",
      "Emit diagnostics as XML with semantic markup, embedding diagnostic types as Base64-encoded TASTy.")
    case SpreadableVarargs extends Feature("spreadable-varargs", "spreadable",
      "Splice any value with a scala.Spreadable instance into a vararg position.")
    case UnboxedPureTypes extends Feature("unboxed-pure-types", "unboxedpure",
      "Do not box pure types with vacuous or pure-tuple capture sets under capture checking.")
    case UnionCaptures extends Feature("union-captures", "unioncaps",
      "Classify and preserve capture information on union types under capture checking.")
  end Feature

  export Feature.*

  /** Every feature, in the order a bare `-Z` lists them. */
  val features: List[Feature] = Feature.values.toList

  /** Is `feature` enabled with its `-Z<name>` flag in this context? */
  def enabled(feature: Feature)(using Context): Boolean =
    ctx.settings.Zfeature(feature).value

end Proscala
