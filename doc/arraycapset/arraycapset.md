# Accept a capture set on `Array` without separation checking

A capture set written on an array type, `Array[Byte]^`, is accepted in a file compiled with capture checking but without separation checking, where upstream rejects it as a capture set on a pure type.

## Context

Whether an array is a capability depends on how a file is compiled. Under separation
checking (`language.experimental.separationChecking`), mutability is tracked: a plain
`Array[T]` is a read-only view, and writing needs an exclusive reference, `Array[T]^`.
Under capture checking alone, mutability is not tracked, and an array is treated as an
ordinary pure value.

The compiler decides purity from a class's *self type*. `scala.Array` is declared

```scala
final class Array[T](_length: Int) extends java.io.Serializable with java.lang.Cloneable { self: Array[T] =>
```

and a self type with no capture set says that instances capture nothing: the class is
pure. `isPureClass` in `cc/CaptureOps.scala` makes the one exception this needs — an
array is not pure "under strict mutability", which is separation checking.

The phase which prepares types for capture checking, `Setup`, refuses a capture set
written on a pure type, on the grounds that it can mean nothing:

```scala
// cc/Setup.scala, finalizeCapturing
case CapturingType(parent, refs) =>
  if parent.isAlwaysPure && !tptToCheck.span.isZeroExtent then
    fail(em"$parent is a pure type, it makes no sense to add a capture set to it")
```

## The problem

Until upstream #27694, a self type without an explicit capture set was trusted only
during the capture checking phase proper, not at `Setup`, because `Setup` has not
processed the self types of the classes being compiled. #27694 trusts it at `Setup` as
well for a class which was *not* defined in the current run, since a class loaded from
TASTy had its self type processed when it was compiled:

```scala
// cc/CaptureOps.scala, pureBaseClass — upstream
case selfType =>
  (isCaptureChecking || !bc.isDefinedInCurrentRun)
  && selfType.exists && selfType.captureSet.isAlwaysEmpty
```

That is right for the primitive types it was written for, but `Array` is loaded from
TASTy too. Without separation checking nothing exempts it, so it is now pure at `Setup`,
and this is rejected:

```scala
import language.experimental.captureChecking

def allocate(size: Int): Array[Byte]^ = new Array[Byte](size)
// error: Array[Byte] is a pure type, it makes no sense to add a capture set to it
```

It does make sense: the same line is how an exclusive array is written under separation
checking, and it had compiled either way before. Worse, the type need not be written in
the file that fails. A library compiled *with* separation checking may allocate an array
in an inline method,

```scala
// lib.scala — capture checking and separation checking
opaque type Arr[element] = scala.Array[element]
object Arr:
  inline def allocate(size: Int): Arr[Byte]^ = new scala.Array[Byte](size)
```

and a consumer compiled with capture checking alone, on calling it, gets the inlined
body with its `Arr[Byte]^` — and the error, at its own call site, in code its author did
not write. The library compiles cleanly, so its author cannot see the problem.

This is how it was found. Soundness's Galilei has a WASI filesystem backend, compiled
with separation checking, whose inline read method copies into a freshly allocated
`Array[Byte]^`; the WASI test guest, compiled without, inlines it and stopped compiling
when the 3.10 stream moved past #27694. [`repro/`](repro/) has both forms.

## The solution

The patch keeps upstream's change for every class but `Array`, whose self type is not
trusted before the capture checking phase:

```scala
// cc/CaptureOps.scala, pureBaseClass
case selfType =>
  (isCaptureChecking || !bc.isDefinedInCurrentRun && bc != defn.ArrayClass)
  && selfType.exists && selfType.captureSet.isAlwaysEmpty
```

This restores exactly what `Array` had before #27694. At `Setup` it is not known to be
pure, so a capture set on it is accepted, whether written or inlined; during capture
checking, in a file without separation checking, it is pure as before, and the capture
set has no effect. Under separation checking nothing changes, since `isPureClass`
already excluded arrays there.

The exception is made where purity is decided, rather than where the error is reported,
so that it holds however the array type is reached: `isAlwaysPure` looks through
aliases and the proxies inlining leaves behind, which is how the opaque `Arr[Byte]`
above, seen by the consumer as `lib$package$_this.Arr[Byte]`, comes to be an array.

The fix is always on: it only turns a rejected program into an accepted one. It is
needed from upstream #27694 on, which so far is upstream `main` alone.
