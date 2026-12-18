# Keep the capture set of an inline by-name parameter read from TASTy

Stops the capture checker refusing a capturing argument for an `inline` by-name parameter of an inline method defined in another compilation run.

## Context

Under capture checking a by-name parameter is a function in disguise: `body: => T`
is checked as the context function `() ?=> T`, and, like any function, it has a
capture set. Written `=> T` it may capture anything; written `-> T` it is pure.
The compiler records the difference in an annotation on the result type,
`T @retainsByName[…]`, and when the capture checker turns the by-name type into a
function type (`Recheck.mapExprType`, through `Definitions.ByNameFunction`) that
annotation becomes the function's capture set:

```
=> T    is    ExprType(T @retainsByName[any])    and is checked as    () ?->{any} T
```

A method's type holds its parameters' types, and three kinds of parameter are
marked there by a further annotation around the type, which
`MethodType.adaptParamInfo` adds: `@inlineParam` for an `inline` parameter,
`@erasedParam` for an erased one, and `@consume`. For a by-name parameter the
mark goes inside the `ExprType`, around the result type — and so *outside* the
`@retainsByName`:

```
inline body: => T    is    ExprType((T @retainsByName[any]) @inlineParam)
```

`ByNameFunction` looks for `@retainsByName` at the top of the result type only.
With `@inlineParam` in the way it does not find it, and makes the plain, pure
function type, leaving both annotations on the result:

```
() ?-> (T @retainsByName[any] @inlineParam)        printed as    () ?-> T^
```

`mapExprType` already lifted `@consume` out of the way for this reason; the
other two marks were not handled.

None of this mattered while an inline call was expanded before capture checking:
the checker never saw the call. Since upstream #27643 capture checking runs
straight after PostTyper, before inlining, and a call to an inline method is
checked against the method's declared signature. Within one compilation run the
signature is rebuilt from the parameters' own type trees, which carry no
`@inlineParam`, so it is right. For a method read from TASTy there are no trees:
the signature is the pickled method type, and the capture set is lost.

## Reproduction

[`repro/`](repro/) — two files, compiled one after the other:

```scala
// Lib.scala
import language.experimental.captureChecking

class Guard():
  inline def apply[result](inline block: => result): result = block
```

```scala
// Use.scala
import language.experimental.captureChecking

class Cap extends caps.SharedCapability:
  def go(): Unit = ()

def use(using cap: Cap^): Unit = Guard():
  cap.go()
```

```
-- [E007] Type Mismatch Error: Use.scala:7:8
7 |  cap.go()
  |  ^^^^^^^^
  |  Found:    () ?->{cap} Unit^
  |  Required: () ?-> Unit^
  |
  |  Note that capability `cap` cannot flow into capture set {}.
```

Compiled together, the two files are accepted. So are the two runs if the
parameter is not `inline`, whatever the method is.

Soundness has some forty inline by-name parameters, among them `Mutex.apply` in
Rudiments — every `mutex:` block which touches a capability — and `Optional.or`
in Vacuous, whose argument is often `abort(error)`, which captures the tactic
that lets it abort. Each call from another module was refused.

## Solution

`mapExprType` now takes an `@inlineParam` or `@erasedParam` mark off the result
type before the function type is made, and puts it on the function type, where
the mark of a parameter which is not by-name already is:

```scala
def mapExprType(tp: Type)(using Context): Type = tp match
  case ExprType(AnnotatedType(rt, annot))
  if annot.symbol == defn.InlineParamAnnot || annot.symbol == defn.ErasedParamAnnot =>
    AnnotatedType(mapExprType(ExprType(rt)), annot)
  case ExprType(rt) =>
    rt.getAnnotation(defn.ConsumeAnnot) match
      case Some(annot) => AnnotatedType(mapExprType(ExprType(rt.dropAnnot(defn.ConsumeAnnot))), annot)
      case None => defn.ByNameFunction(rt)
  case _ => tp
```

The result, `(() ?->{any} T) @inlineParam`, is what the same parameter has when
its method is compiled in the same run. The `@consume` case goes through the
same function again, so that a parameter with more than one mark loses none.

The patch is always on: it only accepts programs which were refused, and which
are accepted when compiled in one run. It applies from upstream #27643 on;
before that, the checker never met an inline call.
