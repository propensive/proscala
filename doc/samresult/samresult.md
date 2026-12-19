# Check the body of a SAM closure against a fresh result of the method it implements

Lets a lambda for a SAM type return a fresh capability which is made of more than one, as the class it stands for may.

Always on: it only turns programs that upstream rejects into accepted ones.

## Context

A method whose result type is `Stream^` promises a *fresh* capability: one
which nobody else has. Its body may build that out of several. Here the stream
keeps the iterator it is given, which is itself fresh, and has state of its
own:

```scala
object Stream:
  def apply(iterator: Iter^): Stream^{iterator, caps.any} = ...

def stream(json: String): Stream^ = Stream(emit(json))    // emit gives an Iter^
```

The body's type captures two fresh capabilities — the hidden iterator and the
stream's own — and both *flow into* the one of the declared result. That is how
an expected type works: a root capability in it takes in whatever the
expression captures.

A lambda can implement such a method, where the method is the only abstract
one of its type (a SAM type). Since upstream #27643 capture checking sees the
lambda as a lambda, before `ExpandSAMs` makes a class of it, and a new check,
`checkSAMClosure`, makes sure that the anonymous function is a fit
implementation of the method. It does so by comparing the two as *function
types*.

But the method's result type is never the expected type of the lambda's body.
The checker deliberately does not pass a SAM method's result down (a comment
records failures in the standard library when it did), so the anonymous
function's result is simply whatever was inferred: `Stream^{fresh, fresh²}`.
Compared as types, rather than expression against expected type, two fresh
capabilities do not conform to one: the first is identified with the method's,
and the second has nowhere to go.

## Reproducing it

```scala
import language.experimental.captureChecking
import language.experimental.separationChecking
import caps.*

trait Monitor extends SharedCapability

class Iter extends Mutable:
  update def next(): Int = 1

trait Stream extends ExclusiveCapability:
  def read(): Int

object Stream:
  def apply(iterator: Iter^): Stream^{iterator, caps.any} =
    new Stream:
      def read(): Int = iterator.next()

trait Streamable[T]:
  def stream(value: T): Stream^

def emit(s: String)(using monitor: Monitor): Iter^ = Iter()

def streamable(using monitor: Monitor): Streamable[String]^{monitor} =
  json => Stream(emit(json))
```

```
Found:    (json: String) -> Stream^{fresh, fresh²}
Required: (value: String) ->{monitor} Stream^{fresh³}

Note that capability `fresh²` cannot flow into capture set {fresh⁴}.
```

Written as `new Streamable[String] { def stream(json: String): Stream^ = ... }`
it is accepted, and so is the same lambda where a function type
`String => Stream^` is expected. This is every `Streamable` instance in
Soundness which serializes on the fly — JSON, XML, YAML, CBOR:

```scala
given streamable: (formatting: Formatting, monitor: Monitor, probate: Probate)
=>  ( (Json is Streamable by Text over Credit)^{monitor} ) =
  json => zephyrine.Stream(emit(json))
```

## Solution

In `recheckClosureBlock` (`cc/CheckCaptures.scala`) the result type of a SAM
method is now passed down to the lambda's body in one case: where it is a fresh
capability, `T^`, and does not depend on the parameters.

```scala
mt1.resType match
  case resType @ CapturingType(_, refs)
  if paramss.tail.isEmpty && !mt1.isParamDependent
      && refs.elems.exists(_.core.isInstanceOf[ResultCap])
      && resType.isValueType && !hasCapsetVars(resType) =>
    inContext(ctx.withOwner(anonfun)):
      updateResult(Internalize(mt1)(resType))
      samResultsPassed += anonfun
  case _ =>
```

The body is then checked against it, exactly as a method's body is. Having
been, the result is left out of `checkSAMClosure`'s comparison for that lambda,
which goes on comparing the parameters and the lambda's own capture set:

```scala
val resultChecked = samResultsPassed.contains(tree.meth.symbol)
def asFunction(tp: Type) = tp match
  case tp: MethodType =>
    val tp1 = if resultChecked then tp.derivedLambdaType(resType = defn.UnitType) else tp
    tp1.toFunctionType(alwaysDependent = true)
  case _ => tp
```

The comparison of results did one more thing: a fresh result must not hide a
parameter of the lambda, or a capability of an enclosing method, and a method's
`fresh` could not take one in. Checked as an expected type, it can, so
separation checking (`SepCheck.checkValOrDefDef`) now checks the result which
was passed down exactly as it checks the declared result of a method:

```scala
val samResult = samResultPassed(sym)
if samResult.exists then
  checkType(samResult, tree.tpt.srcPos, TypeRole.Result(sym, inferred = false))
```

```scala
trait Wrapper:
  def wrap(value: Cell^): Box^

def lambda: Wrapper = cell => Box(cell)   // error: result type Box^ hides parameter cell
```

That is the error the class gets, and like the class the lambda is accepted
where the method's parameter is `consume`.

A body which does not fit the result is still an error, now reported at the
body. Every other SAM result is treated as before, and
`JavaCollectionWrappers.scala`, the file upstream's comment names, compiles the
same with the change. None of upstream's capture checking tests changes its
result. The patch adds `tests/pos-custom-args/captures/sam-fresh-result.scala` and
`tests/neg-custom-args/captures/sam-fresh-result-hides.scala`.

## Upstream

A regression of scala/scala3 #27643 (ee3246d667), which introduced
`checkSAMClosure`; the patch is `needed-from` it. Not reported upstream at the
time of writing.
