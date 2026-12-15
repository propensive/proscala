# Capture-check a SAM lambda as the class it stands for

Makes capture checking check a lambda for a single-abstract-method trait exactly as it checks the anonymous class the lambda stands for, on every platform, where upstream checks it so only where the platform cannot keep the lambda.

Enabled with `-Zcheck-sam-closures`: it rejects code that upstream accepts.

## Context

A *SAM type* is a trait or class with a single abstract method, which a lambda
can implement: `val maker: Maker[Cell] = cell => ...` stands for
`new Maker[Cell] { def make(cell: Cell) = ... }`.

Whether the compiler ever makes that class is decided by a phase called
`ExpandSAMs`, by asking the platform. The JVM can implement most traits with a
lambda (through `LambdaMetafactory`), so there the lambda stays a `Closure` node,
typed as the trait. Scala.js can do that only for function types and JavaScript
functions, so under `-scalajs` the lambda for any other trait becomes an
anonymous class, with a member which forwards to the lambda's body. The same
happens on the JVM for the SAM types a lambda cannot implement there, such as an
abstract class.

`ExpandSAMs` runs before capture checking. So capture checking sees two
different things for the same source, and it checks them differently:

- an **anonymous class** is checked as any class is: its member's body against
  the result type the trait declares, the member against the one it overrides,
  the result against the parameters it may hide, the parent's type arguments,
  and what the class itself retains;
- a **`Closure` node with a SAM type** is given the type written on it. Its
  method is never compared with the trait's.

The second is a hole. The lambda's result type is inferred, so whatever its body
retains becomes its result, and nothing asks whether the trait's method allows
that.

## Reproducing it

```scala
import language.experimental.captureChecking

trait Maker[self]:
  def make(value: self): () -> Int

class Cell(var count: Int)

// `make` promises a pure function, but the one this returns retains `cell`
def lambda[retained^]: Maker[Cell^{retained}] = cell => () => cell.count

// so a capability escapes as a pure function
def escape(cell: Cell^): () -> Int = lambda[{cell}].make(cell)
```

On the JVM, and on Scala Native, this compiles. Under `-scalajs`, and on every
platform if `lambda` is written as `new Maker[Cell^{retained}]: ...`, it is an
error:

```
Found:    () ->{cell} Int
Required: () -> Int
Note that capability `cell` cannot flow into capture set {}.
```

The reproduction has two more of the same kind: a result which hides its
parameter, which separation checking rejects for the class (`method wrap's
result type Box^ hides parameter cell`), and a type argument which captures the
root capability (`Type variable self of trait Maker cannot be instantiated to
Cell^`). The patch's tests add a fourth, a parameter ascribed with a type purer
than the trait gives it.

## The solution

Rather than teach the closure's path each check the class's path makes, the
patch has only one path. Under the flag, in a compilation unit which is capture
checked, `ExpandSAMs` expands the lambdas the platform could have kept as well,
and marks each block it expanded for this reason alone:

```scala
case SAMType(_, tpe)
if ExpandSAMs.isPlatformSam(tpe.classSymbol.asClass) && !ExpandSAMs.checksPlatformSams =>
  tree   // upstream: keep the closure
```

Capture checking then finds an anonymous class, on every platform, and checks it
as it always has under Scala.js. A new phase, `RestoreSAMs`, runs straight after
capture checking, and turns each marked block

```scala
{ def $anonfun(cell) = ...; { final class $anon extends Maker[...] { def make(value) = $anonfun(value) }; new $anon() } }
```

back into the closure it was:

```scala
{ def $anonfun(cell) = ...; closure($anonfun: Maker[...]) }
```

So what is emitted does not change: with and without the flag, a source which
compiles gives the same class files, and the JVM still gets an `invokedynamic`
lambda. Nothing changes under `-scalajs`, where the only lambdas the platform
keeps implement JavaScript functions.

Because the lambda is checked as the class, it is held to *all* the rules of a
class, including one which is easy to meet: an instance retains a capture
parameter which its member's signature names. This is rejected, as the class
written out is on every platform,

```scala
def lambda[retained^]: Maker[Cell^{retained}] = cell => () => 1
// Reference `retained` is not included in the allowed capture set of the
// enclosing anonymous class
```

and is accepted with the instance typed `Maker[Cell^{retained}]^{retained}`.

A lambda for a *function* type is not affected: it is never a class on any
platform, and is checked as upstream checks it.

## Where it applies

Upstream #27643 (`ee3246d667`, on `main` in December 2026) moved capture
checking to straight after `PostTyper`, which is before `ExpandSAMs`: from there
no platform expands a lambda before it is checked, so the platforms agree, and
upstream compares a SAM lambda's method with the one it implements in place
(`CheckCaptures.checkSAMClosure`). The patch is `obsolete-from` that commit, and
the flag is accepted there and does nothing. The three sources above are
rejected there on the JVM and under `-scalajs` alike, with or without the flag,
each as a mismatch between the lambda's type and the type of the method it
implements; the reproduction checks that.

## Cost

Checking in place would be cheaper, and the patch does not do it: every check
the class's path makes, now or in a later upstream, would have to be made a
second time for closures, and kept in step by hand. The price of one path is
paid in compilation time, under the flag only, and only in a compilation unit
which is capture checked:

- for each such lambda `ExpandSAMs` makes a class symbol, a constructor and a
  forwarding member, which `RefChecks` and the initialization checker then see;
- capture checking checks a class and its member as well as the lambda's body;
- `RestoreSAMs` traverses the unit once more, and the class is garbage.

On a source of nothing but 2,000 one-line lambdas for a SAM trait, the
capture-checking phase took about two and a half to three times as long with
the flag as without it (around 1.2 s against 3.1 s in a cold compiler), the
group of phases `ExpandSAMs` is in several times as long (0.2 s against 1 s),
and `RestoreSAMs` 20–50 ms. That is about a millisecond for each lambda, in a
compiler which has not warmed up, and it is the worst case: the cost is in
proportion to the number of SAM lambdas, and code is mostly something else.

Nothing is paid at run time. The classes are gone before any later phase, so
the class files are those the compiler writes without the flag.

## Relevance to Soundness

Soundness writes most typeclass instances as lambdas for SAM traits, and builds
many modules for the JVM, Scala.js and Scala Native. Two instances in
`murmuration` (`Traversable`'s and `Convertible`'s, for `Chain`) compiled on the
JVM and Scala Native and failed only in the Scala.js build, with the first two
errors above: the code was wrong on every platform, and one of three said so.
With the flag, the JVM build says so too.
