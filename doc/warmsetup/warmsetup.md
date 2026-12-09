# Have `Setup` transform a denotation brought forward from a run without it

Makes capture checking in a compiler which compiles several runs report what a new compiler would, where it lost an error, or added one, according to which library methods an earlier run without capture checking had used.

## Context

A **run** is one compilation of some sources. A compiler started for each
compilation has one run, but a REPL, a build server, or a tool which compiles a
corpus in one process keeps a single compiler and gives it many, because the
symbols it has read from the classpath need not be read again.

What the compiler knows of a symbol at a given phase is its **denotation**: its
type, its flags, its owner. Phases change these — erasure rewrites every type —
so a symbol has a chain of versions, each valid for a range of phases. A phase
which changes denotations is a *denotation transformer*, and a version is made
lazily, by running the transformers between the last version and the phase
which asks. A version a transformer leaves unchanged simply has its range
extended across that transformer.

Capture checking has two such phases. `Setup` gives a symbol the type the
checker works with: for a method of a capture-checked library, the type that
was written, with the capture sets it implies added — a parameter of a class
which extends `caps.SharedCapability` is tracked, a context function's result
is fresh. The checker's own transformer then puts back the type from before
`Setup`, for the phases after it.

Neither is of any use to a run in which no unit is capture checked, so such a
run **unlinks** both transformers once its first phase has shown that there is
no such unit (`Run.scala`). The version of `lib.safely` which that run's later
phases ask for is therefore one version, valid from the typer to well past the
checker.

When the next run starts, each symbol it meets is *brought forward*
(`SingleDenotation.bringForward`): every version in its chain is stamped with
the new run, **with the range of phases it had**. Nothing is transformed again.
So if the next run does check captures, `Setup` is linked, but is never asked
about `lib.safely`: a version valid at the checker's phase is already there,
with the type as it was read. A library method the earlier run did not take
past the typer has no such version, and is transformed as it should be. The
checker then compares types of which some have their implied capture sets and
some do not.

A run which does check captures can leave the same thing behind: a library
symbol first asked for after the checker has finished passes `Setup`
untransformed, as `Setup` does nothing by then.

Upstream's compiler does the same.

## How to reproduce

[`repro/`](repro/) has a library, compiled with capture checking:

```scala
trait Tactic extends caps.SharedCapability

def safely[result](body: Tactic ?=> result): result = body(using new Tactic {})
def parse(text: String)(using Tactic): Int = text.length
```

and a driver which compiles two sources in one compiler, each in a run of its
own. The first has no capture checking, and uses one method of the library:

```scala
object Earlier:
  def f = lib.safely
```

The second has, and is wrong: the capability leaks out of `safely` in a closure.

```scala
import language.experimental.captureChecking
object Checked:
  val later = lib.safely(() => lib.parse("x"))
```

| The earlier run used | `Checked`, after it |
| --- | --- |
| nothing of `lib` | the error, as in a new compiler |
| `lib.safely` | no error |
| `lib.parse` | the error, and a spurious `Found: (contextual$1 : lib.Tactic)` |

In Soundness, whose `ThrowTactic`s are such capabilities, this was met in Fuel,
which compiles a corpus of documentation in one compiler: a fragment which
capture checking rejects compiled once an earlier document had called the same
library method.

## Solution

The version is recognized by its shape — valid on both sides of `Setup` — and
not by which run made it, which covers both ways of making one. Where a run has
not unlinked `Setup` (`setupUnlinked`, in `PhasesBase`), bringing a chain
forward ends such a version at `Setup`:

```scala
private def reopenForSetup(setupId: PhaseId)(using Context): Unit = this match
  case symd: SymDenotation
  if validFor.firstPhaseId <= setupId && setupId < validFor.lastPhaseId
      && !symd.flagsUNSAFE.is(Package) =>
    val valid = validFor
    val checkerId = setupId + 1
    val isLatest = nextInRun.validFor.firstPhaseId <= valid.firstPhaseId
    if isLatest || valid.lastPhaseId <= checkerId then
      validFor = valid.withLastPhaseId(setupId)
    else if symd.isCompleted then
      val later: SingleDenotation = symd.copySymDenotation()
      validFor = valid.withLastPhaseId(setupId)
      later.insertAfter(this)
      later.validFor = Period(valid.runId, checkerId + 1, valid.lastPhaseId)
  case _ =>
```

The phase of the checker is then without a version, and the first to ask for
one has `Setup` make it. The phases after the checker keep what they had: where
later versions follow, a copy of the version takes the rest of its range — it
is what the checker's transformer would have made — so that those later
versions stay. They cannot all be made again: a symbol from the source of an
earlier run, as a REPL's earlier lines are, has versions which tree
transformers installed, and its tree is gone.

A chain could not have a gap before, so the two searches in
`SingleDenotation.current` learn of one: going forward stops at a version
which is followed by a gap, and going back, on finding no version for the
phase, goes forward from the last one before it.

A run without capture checking unlinks `Setup` after its first phase, and from
then on brings chains forward exactly as before. The few symbols met before
that — the root imports — are reopened, and their one version simply extended
again.

The fix is always on. It leaves alone what else a later run can inherit from an
earlier one with other options: see [warmretains](../warmretains/warmretains.md)
for the capture sets written in a signature, which are lost another way.
