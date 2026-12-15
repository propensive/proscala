# Widen skolems in retains sets to the top capability

Stops the capture checker from rejecting `@retains` annotations that contain a
`SkolemType`, by widening the skolem to `caps.any` — the standard sound
over-approximation for a capability that cannot be named.

Enabled by `-Zretains-skolems` ([zflags](../zflags/zflags.md)); without it, upstream's code runs at every site this patch touches.

## Context

A dependent result type can retain one of its parameters:

```scala
given text: (tactic: Tactic[JsonError]) => (Text is Decodable in Json)^{tactic, caps.any}
```

When such a given is applied — for instance during `summonInline` resolution inside an
inline method — and the argument for the retained parameter is not a stable path, the
substitution places a *skolem* (`?n : T`) in the result's capture set: the skolem stands
for "the particular, unnameable value of that argument". The inliner then binds the
resolved evidence to a proxy val (`contextual$n`) whose declared type carries the
skolem-bearing `@retains` annotation.

`RetainingAnnotation.sanitize` already anticipates these skolems: it maps them to
`SkolemType(Any)` to prevent a compile-time blowup from their infos (see i24556), with
the stated assumption that a skolem in a retains set is illegal anyway and will be
reported.

## The problem

That assumption only holds for *inferred* types, where `Setup` discards the annotation
and re-infers the capture set (which is why the i24556 tests pass). The inline proxy's
type is *explicit*, so `Setup` interprets the annotation as written: `toCapability`
reached its fallthrough and threw `IllegalCaptureRef`, reported as:

```
Illegal capture reference: (?1 : Any)
```

The user can neither cause nor avoid this in source — skolems cannot be written — and
whether the substitution produces a skolem at all depends on symbol-completion order:
the same file compiled under zinc (sbt/mill) and under batch `dotc` gave *opposite*
verdicts, and the verdicts flipped between toolchain builds. In the Soundness tree this
broke `ethereal.test`/`profanity.test`/`exoskeleton.test` (evidence chains reaching
capability-typed `Decodable` givens through `summonInline` under staging quotes),
blocking the attested build.

## The solution

In `toCapability`, map a `SkolemType` to `GlobalAny` (`caps.any`). Widening an
unnameable capability to the top capability is the standard sound approximation in
capture checking: consumers must assume the value may capture anything, so the
approximation can only make checking more conservative, never less. The skolem's
underlying captures cannot be recovered at this point anyway — `sanitize` has already
erased its info to `Any`.

In the motivating cases the retained set is `{?n, caps.any}` (capability-typed
evidence in the Soundness codebase always includes `caps.any` alongside the tactic),
so the widening does not even change the set's meaning.

The [reproduction](repro/README.md) is 21 self-contained lines. It needs three things
together, and compiles cleanly without any one of them: the tactic must come from a
given *method* (an application, so the inline argument is unstable and gets a skolem;
Soundness's `throwUnsafely` is such a given), the summoned given's result must retain
its parameter (`Decodable^{tactic}`), and the evidence must be resolved by
`summonInline` and passed to an inline context-function argument, as Soundness's
`provide` does.

## Code

`compiler/src/dotty/tools/dotc/cc/CaptureOps.scala` — one new case in `toCapability`:

```scala
case _: SkolemType =>
  GlobalAny
case _ =>
  throw IllegalCaptureRef(tp)
```

## Relevance to Soundness

Soundness's honest codec capabilities type tactic-requiring `Decodable`/`Encodable`
instances as capabilities (`^{tactic, caps.any}`). Any test or downstream module that
reaches such evidence through `summonInline` with an unstable tactic argument — the
`superlunary`/`exoskeleton` staging rigs are the first — failed to compile depending on
compilation order, which made `make attest` (zinc) fail while spot checks (batch)
passed, and vice versa.

## From upstream #27643

Upstream #27643 (`ee3246d667`, on `main` in December 2026) moved capture
checking to straight after `PostTyper`, before the inliner: a call of an
ordinary `inline` method is checked against the method's signature, and its
expansion is never checked. What this patch is about then arises only for
the expansion of a `transparent inline` method, which Typer makes before capture checking. The patch is kept
for that case, and the reproduction is written with `transparent inline`, which
shows the problem on every upstream the patch applies to.
