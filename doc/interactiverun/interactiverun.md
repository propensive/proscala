# Let an interactive driver be extended, a run of it be cancelled, and a run say how it ended

Makes `InteractiveDriver` something a language server can be built on and not copied: a subclass supplies the compiler, another thread can cancel a run, and a run says whether it finished, was cancelled or failed.

Always on: it widens accesses and adds methods, and a driver which is not extended, and whose `cancel` is not called, does what it did.

## Context

`dotty.tools.dotc.interactive.InteractiveDriver` keeps a compiler between runs
and types one file at a time: `run(uri, text)` types the text, keeps the typed
tree as the file's, and returns the diagnostics. That is what an editor's
language server wants beneath it, and upstream's presentation compiler is built
on it.

A server holds a file as it is in the editor. It types the file a moment after
an edit, and must **abandon that typing when the next edit arrives**, since the
answer is by then to a question nobody is asking. Four things stood in the way:

- **Nothing could stop a run.** One thing ends typing within a file:
  `Run.isCancelled`, which `Typer.typed` and implicit search read at every call.
  The run was made inside `run`, and another thread could not safely reach it.
- **A stopped run would have been kept.** `run` stored the unit's tree as the
  file's whatever had happened; a cancelled run's tree is mostly untyped.
- **A fatal error looked like success.** `run` caught `FatalError`, closed the
  file and returned `Nil`: no diagnostics, as for a file with nothing wrong.
- **The compiler could not be replaced.** `private val compiler = new
  InteractiveCompiler`, so a subclass could not add a phase.

And import suggestions borrowed the one flag. A test of a given which might be
imported is allowed half a second; a timer sets `isCancelled`, and the test,
once back, sets it to `false`:

```scala
if task.cancel() then // timer task has not run yet
  assert(!run.isCancelled)
else
  while !run.isCancelled do () // wait until timer task has run to completion
  run.isCancelled = false
```

A cancellation which arrived meanwhile was unset, or failed the assertion.

## How to reproduce it

[`repro/`](repro/README.md) has a driver which extends `InteractiveDriver`, and
does each of these in turn:

```scala
class Session(settings: List[String]) extends InteractiveDriver(settings, CachedLogicalPackage.none):
  override protected def newCompiler(using Context): Compiler = new InteractiveCompiler:
    override def phases: List[List[Phase]] =
      val parser :: rest = super.phases: @unchecked
      parser :: List(new Parsed(Session.this)) :: rest
```

None of it compiles against upstream's driver.

## The solution

In `InteractiveDriver`:

```scala
override protected def newCompiler(using Context): Compiler = new InteractiveCompiler
private val compiler: Compiler = newCompiler(using myInitCtx)

def cancel(): Unit =
  val run = myRun
  if run != null then run.isCancelled = true

def compile(uri: URI, sourceCode: String): InteractiveDriver.Outcome
```

- **The compiler** is made by `newCompiler`, which `Driver` has already. It is
  called once, while the driver is constructed, so an override can use its
  constructor's parameters and none of its other fields.
- **`cancel()`** cancels the run in progress, from any thread. Typing ends soon
  after, and the driver's progress callback then says the run is cancelled, so
  no later phase is begun for the file: that matters to a subclass whose
  compiler has more phases than the typer's. Between runs it does nothing, and
  does not cancel the next one.
- **`compile`** is `run` with an answer which says how the run ended:

  ```scala
  enum Outcome:
    case Finished(diagnostics: List[Diagnostic])
    case Cancelled
    case Failed(error: FatalError)
  ```

  Unless the run finished, nothing of it is kept: the file's source, trees and
  unit, and the current context, are what they were. `run` is written in terms
  of it, and still closes the file on a fatal error.
- `myInitCtx` and `myProgressCallback` are protected, and a subclass can assign
  `currentCtx`.

Import suggestions have a flag of their own, `Run.importSuggestionTimedOut`, and
the typer and implicit search end on either, `Run.isHalted`. Nothing sets
`isCancelled` back.

A cancelled run throws nothing. What the typer has not reached when it is halted
is given the wildcard for its type, and the code which asked for the type may not
expect that: an application whose function was left untyped throws
`java.lang.Error: unexpected type` (`Applications.handleUnexpectedFunType`),
about once in fifty cancellations of the reproduction's file. `compile` takes
whatever a cancelled run throws, unless it is fatal (`scala.util.control.NonFatal`),
for the cancellation, and answers `Cancelled`; what a run which was not cancelled
throws is thrown as before.

A cancelled run leaves the compiler fit for the next: the reproduction types the
same file again in the same driver, with no errors, and does so after sixty runs
cancelled at different moments.

## What it does not do

A suggestion is made when a diagnostic's message is first read. The driver's
reporter reads a message during the run only to decide whether to hide an error
which follows another; the message of a file's only error is read later, by
whoever shows it, when no run is in progress and `cancel` does nothing. A
suggestion made then runs to its own timeout (`-Ximport-suggestion-timeout`).

An interrupted thread is treated as it was: the phases skip their units, and the
run is not reported as `Cancelled`.

## Relevance to Soundness

Fever, the presentation compiler of the Soundness toolchain, is to hold a module's
open files in such a driver. Its compiler is to have a phase between the parser and the
typer which replaces a method which does not compile by one of the type it last
had, so that the rest of the file is typed as if it were sound; and each edit
is to cancel the typing the edit before it began.
