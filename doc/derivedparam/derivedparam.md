# Find a parameter beneath a derived capability in a capture annotation

Makes a method whose result names a parameter only as a derived capability (`ref.rd`, `ref*`) or a path (`ref.f`) have that result instantiated at every call, where it was left uninstantiated, or not, by the order of the sources.

Always on: the off state is a capture checker which gives two answers for one
program. Nothing is accepted or rejected which upstream does not already
accept or reject in one order of the same sources.

## Context

A method's result may mention its parameters:

```scala
def apply(ref: Ref^{any.rd}): View^{ref.rd}
```

The view this makes reads whatever `ref` is. At a call, `View(counter)`, the
compiler has to *instantiate* the result, replacing the parameter by the
argument: `View^{counter.rd}`. That costs something, and most methods do not
need it, so a method type works out once whether its result depends on its
parameters, and remembers the answer (`MethodType.dependencyStatus`).

The capture set of a type is kept in two forms. To the capture checker
`View^{ref.rd}` is a *capturing type*, and the dependency status looks through
its capture set: a parameter counts whether it is there as `ref`, beneath a
derived capability (`ref.rd`, `ref*`), or at the start of a path (`ref.f`).
Everywhere else, and wherever the checker itself sets capture sets aside
(`Mode.IgnoreCaptures`), the same type is an ordinary type with an annotation,
and the annotation is asked instead:

```scala
// Types.scala, depStatus
case CapturingType(parent, refs) => … compute(status, ref.coreType, theAcc) …
case _ => if tp.annot.refersToParamOf(thisLambdaType) then TrueDeps else …
```

## The problem

`CaptureAnnotation.refersToParamOf` knew only the first of the three forms:

```scala
refs.elems.exists {
  case TermParamRef(tl1, _) => tl eq tl1
  case _ => false
}
```

So for `View^{ref.rd}` the two forms disagreed, and the answer which was
remembered was that of whoever asked first.

One who asks with capture sets ignored is the override check which ends the
capture checking of each compilation unit (`RefChecks.checkMemberTypesOK`,
under `Mode.IgnoreCaptures`). It looks members up by signature, and for an
*overloaded* method that means taking the result type of each alternative,
which asks for the status. From then on the method is taken not to depend on
its parameters.

A call in a unit checked *before* the method's own unit is therefore right, and
a call in one checked *after* it gets the result as declared:
`View^{ref.rd}`, where `ref` is still the parameter of `apply`. Two things
follow, and which unit is checked first is the order of the sources on the
command line:

- a spurious mismatch, `Found: View^{ref.rd}`, `Required: View^{ref².rd}`;
- worse, an error which is not reported. A capture set naming a parameter of
  some other method says nothing about the argument, so the separation checker
  does not see that the view reads it.

Printing hides the fault: `-Xprint:cc` and `-Ycc-log` show the method's type,
which asks for the status first, in the ordinary mode.

Upstream's compilers have this from 3.9.0 on.

## How to reproduce it

[`repro/`](repro/README.md) has the method above, with an overload, and two
callers. Compiled after the definitions, `val view: View^{ref.rd} = View(ref)`
is a type mismatch; compiled before them it is accepted. And this call, which
has a form read `ref` through its view while it is given `ref` to write to, is
accepted after the definitions and rejected before them:

```scala
def conduct(ref: Ref^): Unit =
  val view = View(ref)
  Form(view).fill(ref)   // Separation failure … The two sets overlap at : {ref}
```

## In Soundness

This is how it was met. Ultimatum's `Tui.Screen(terminal)` returns a
`Screen^{terminal.rd, any}`, and `conduct` builds a `Form` over it and runs it
on `terminal.eventIterator()`, which hides `terminal`. A build which sorts its
sources gives `ultimatum.Tui.scala` before `ultimatum_core.scala`, so the
failure was never reported and the code was merged; another order of the same
twenty files gave two errors. With the patch both orders give the two errors.

## The solution

`refersToParamOf` looks beneath a derived capability (`coreType`) and down a
path, as the dependency status does for a capturing type, so both forms of one
type give one answer:

```scala
override def refersToParamOf(tl: TermLambda)(using Context): Boolean =
  def isParam(tp: Type): Boolean = tp match
    case TermParamRef(tl1, _) => tl eq tl1
    case tp: TermRef => isParam(tp.prefix)
    case _ => false
  refs.elems.exists(elem => isParam(elem.coreType))
```

The answer can only change from "does not depend" to "depends", which costs an
instantiation at each call and is always sound. Of the 910 tests in upstream's
`tests/pos-custom-args/captures` and `tests/neg-custom-args/captures`, none
changes its outcome. The patch adds one of each, each a pair of sources in the
order which went wrong.
