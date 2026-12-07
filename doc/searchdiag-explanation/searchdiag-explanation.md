# Expand an `@internal.explanation` given only to explain a failed search

A given marked `@scala.annotation.internal.explanation` is never a candidate in an implicit search: the compiler expands it once, when it has a missing-argument error to report, and uses what its macro reports as that error's message.

Enabled by `-Zexplanation-givens` ([zflags](../zflags/zflags.md)); without it the annotation means nothing. It builds on [searchdiag](../searchdiag/searchdiag.md), whose `DiagnosticFailure` carries the message, but not on its flag. The annotation ships in the supplementary `proscala-library` jar; see [compatibility.md](../compatibility.md).

## Context

[searchdiag](../searchdiag/searchdiag.md) lets a given explain why a search failed: marked `@internal.diagnostic`, it is tried as a candidate, its macro aborts, and the errors it reported become the message if the whole search fails. That suits a given for one type, which is tried only when that type is sought: Soundness has several, such as the one which says that a case class has no field of the name a lens was asked for.

It suits a *catch-all* badly. Soundness's Frontier has one,

```scala
@scala.annotation.internal.diagnostic
transparent inline given explainMissingContext: [any] => any = internal.explanation[any]
```

whose macro makes the search again without itself and draws a tree of the candidates tried, what each still requires, and the instances on the classpath which would do. As a candidate it has three costs.

- **It is tried in searches which succeed.** A `[T] => T` in lexical scope is a candidate for every type, and is tried before anything in implicit scope. Wherever an instance comes from a companion, the catch-all is expanded first, makes the whole search itself, and aborts, so that the compiler can make the search again.
- **It is tried at every level.** The search the macro makes tries candidates, whose own requirements are searched for, with the catch-all a candidate in each. The work doubled with each level of a chain of givens: resolving one given with a three-deep chain beneath it took 38 seconds, where it took four without the catch-all (propensive/soundness#2629).
- **It has to pose as a candidate.** A candidate which is never the answer needs the special cases searchdiag carries for it: its failure must not be inverted under `NotGiven`, and it must fail where it could not be expanded. Frontier needs more of its own, since a candidate's type variables are instantiated before its macro runs.

All three follow from one thing: an explanation is wanted only when there is an error to explain, and a candidate is tried whenever there is a search.

## The solution

A second annotation, `scala.annotation.internal.explanation`, marks a given which explains and does nothing else.

**It is left out of every search.** Where the eligible candidates of a search are computed, those marked `@explanation` are removed:

```scala
// Implicits.scala, searchImplicit
if explanationsEnabled then
  preEligible =
    preEligible.filterConserve(candidate => !isExplanation(candidate.implicitRef.underlyingRef.symbol))
```

So a search which succeeds never sees it; nor does a dead end inside one, a `NotGiven`, a `summonFrom`, a default `using` argument, or a search a macro makes with `Expr.summon`.

**It is expanded when the error is built.** Every missing-argument error is made by `missingArgMsg`. There, if the failure has no account of its own already (it is not an ambiguity, nor a `DiagnosticFailure` from an `@internal.diagnostic` candidate), the first `@explanation` given in lexical scope is typed as a candidate for the type sought would be, which expands its macro. The typer state it is typed in is dropped; if its macro reported errors, they are kept, as searchdiag's `DiagnosticFailure`, and rendered verbatim as the message:

```scala
def explained: Tree = arg.tpe match
  case _: AmbiguousImplicits | _: DiagnosticFailure => arg
  case _: SearchFailureType if /* enabled, the phase allows a search, and `pt` is not an error */ =>
    allImplicits(ctx.implicits).find(ref => isExplanation(ref.underlyingRef.symbol)) match
      case Some(ref) =>
        val cand = Candidate(ref, Candidate.Value, 0)
        val typingCtx = ctx.fresh.setExploreTyperState().setFreshGADTBounds
        typedImplicit(cand, pt, EmptyTree, arg.span)(using typingCtx) match
          case SearchFailure(tree) if tree.tpe.isInstanceOf[DiagnosticFailure] => arg.withType(tree.tpe)
          case _ => arg
      case None => arg
  case _ => arg
```

The explanation is asked for the type which was *sought*, once. Under searchdiag the message which survived was the first candidate's to abort, which was often the catch-all's account of some requirement deep in a chain, with nothing to say how the search came to need it. Now the macro starts from the top, and what it finds beneath is its own to follow: Frontier's tree runs from the type summoned, through each candidate and requirement, to what is missing.

The state is an exploring one, as the state a search types its own candidates in is: nothing typed there is kept, and the typer does not hold its trees to having positions, which an inferred type argument of the given need not have. A type sought which is itself an error (`summon[Unknown[Int]]`, where `Unknown` is not found) is not explained: the error in the type has been reported, and is the one to fix. Before 1.6.1 the state was a committable one, and such a search stopped the compiler on the assertion `position not set for … InferredTypeTree`.

An `@internal.diagnostic` given is unchanged, and the two work together: a type's own diagnostic given is a candidate in the searches the explanation's macro makes, and its account is there in the failure for the macro to pass on.

## What it costs

Nothing, where a search succeeds. Compiling `summon[Git.Backend]` from the Soundness issue, to the end of typer, took 36.5 seconds with the catch-all as a candidate and takes 1.7 with it as an explanation, where an empty file takes 1.6. A message is also built for an error in typing which is tried and then abandoned, so an explanation may be made and not shown; that is the price of expanding the macro while the typer's state is still what it was when the search failed.

The given's own body must still be expanded at typer to do anything, so each call from the given to the splice must be `transparent inline`, as for searchdiag.

## Reproduction

`repro/` holds the feature's test files (also `tests/neg-macros/explanation-given/` and `tests/pos-macros/explanation-given/` in the patch); its `README.md` says what each shows.
