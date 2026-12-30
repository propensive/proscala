# Fail plainly when a compiler has no run left, and say how many it has

Makes a compiler which has used up the runs it can number, 65,534 of them, refuse the next with an error which says so, where it threw from deep in the typer on that run and every one after; and lets a compiler, and an `InteractiveDriver`, say how many runs it has left.

Always on: it changes only what happens to a run whose number a period was not made to hold.

## Context

Much of what the compiler knows is true for a while: a symbol's denotation is
valid from one phase of one run to another. That interval is a `Period`, which
packs a run's number and two phases' into one `Int`:

```scala
inline val RunWidth = java.lang.Integer.SIZE - PhaseWidth * 2   // sixteen bits
inline val MaxPossibleRunId = (1 << RunWidth) - 1               // 65,535
```

A `Compiler` numbers its runs as it makes them:

```scala
private var runId: Periods.RunId = Periods.InitialRunId
def nextRunId: Periods.RunId = {
  runId += 1; runId
}
```

(Those are the numbers since upstream #27006, which gave a bit of the run's
number to the phases. Before it, as on the 3.9 line, a run's number has
seventeen bits, and the last is 131,071.)

A batch compilation is one run, or a few. A compiler which is kept is another
matter. A language server keeps one for as long as a project is open and starts
a run at each pause in a file's editing; at a run a second, 65,534 runs are
eighteen hours.

## The problem

Nothing counts the runs. The first has the number 2, and the run after number
65,535 is given 65,536, which a period's sixteen bits hold as 0: `NoRunId`, the
number of no run at all.

That run throws a `NullPointerException` from `NamedType.stableInRunSymbol`,
under whatever asked for a symbol first. Every run after it has a number which
was used before, and throws an `AssertionError`, `denotation class Object
invalid in run 1`, from `SingleDenotation.updateValidity`. The compiler never
recovers, and neither error says that its runs are used up. Neither is a
`FatalError`, which is all that `InteractiveDriver` catches, so they reach
whoever called the driver.

Before upstream #27006 a period had one bit more than the numbers it allowed:
the sign of the `Int`. There the runs go on past the last number, into periods
which are negative, and it is the run after number 262,143 which throws.

## How to reproduce it

[`repro/`](repro/README.md) types a file of two lines with one
`InteractiveDriver` until its runs are used up, and three times more. It takes a
few seconds.

## The solution

`nextRunId` refuses to pass the last number:

```scala
def nextRunId: Periods.RunId = {
  if runId >= Periods.MaxPossibleRunId then throw Compiler.RunsExhausted()
  runId += 1; runId
}
```

`Compiler.RunsExhausted` is a `FatalError` whose message says what happened and
what to do: "this compiler has used up its runs: a compiler numbers its runs up
to 65535, and a new compiler is needed for another". It is thrown as the run is
made, before anything of the run exists, and the count is not moved, so the
compiler is as it was and each later attempt fails the same way.

Being a `FatalError`, it is handled as one wherever a compiler is driven.
`InteractiveDriver.compile` returns `Outcome.Failed` with it, and leaves the
file's trees as they were
([`interactiverun`](../interactiverun/interactiverun.md)); `run` returns no
diagnostics; the batch `Driver` reports it as an error.

So that nobody who keeps a compiler need count its runs too, the compiler says
how many it has left, and the driver passes it on:

```scala
// Compiler
def runsLeft: Int = Periods.MaxPossibleRunId - runId

// InteractiveDriver
def runsLeft: Int = compiler.runsLeft
```

A new driver has 65,533 (131,069 before upstream #27006): its compiler's first
run would have been number 2, and the driver makes one run as it is constructed. The number falls by one with
each run, cancelled and failed runs included, and at 0 the next is refused.

Where a period had a bit to spare, the runs it was never meant to number are
refused too: the limit is the one `Periods` declares, on every upstream.

The number of a run is not made wider. A period is an `Int`, and its other
sixteen bits are the two phases.

## Relevance to Soundness

Fever, the language server for Soundness, keeps an `InteractiveDriver` for each
workspace, and an agent can change a file several times a second. Fever
replaces a driver long before its runs are gone, for the memory it holds; this
is for the failure to be plain in anything which keeps one for longer.
