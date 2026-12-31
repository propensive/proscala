# Map the self type of a class which was not capture checked when it is asked for

Stops capture checking failing with a cyclic reference on a class, compiled without capture checking, which is a base class of its own self type.

Always on: it turns a crash into a compile.

## Context

A capture-checked source can use classes which were compiled without capture
checking. Their types say nothing of what they capture, so the checker makes
them agree with anything: when it first asks for such a class, `Setup` gives it
a new denotation in which every type at an invariant position has a *fluid*
capture set. The class's self type is such a position, and `fluidify` mapped it
there and then:

```scala
case cinfo: ClassInfo =>
  val selfInfo1 =
    inContext(ctx.withOwner(cinfo.cls)):
      atVariance(0):
        this(cinfo.cls.givenSelfType)
  cinfo.derivedClassInfo(selfInfo = selfInfo1)
```

A type gets a capture set only if it needs one, and a type whose class is pure
does not. Whether a class is pure depends on its base classes. So mapping the
self type of one class asks for the base classes of another.

That other class can be one which extends the first:

```scala
trait Info:
  self: Run =>

class Run extends Info
```

The base classes of `Run` are found by asking each of its parents for theirs,
and so for `Info`'s denotation. During capture checking that is the denotation
`Setup` makes, which maps `Info`'s self type, which asks whether `Run` is pure,
which asks for the base classes of `Run`: the ones being computed.

```
CyclicReference: Cyclic reference involving class Run
The error occurred while trying to compute the base classes of class Run
  which required to compute the base classes of class Run
```

It needs capture checking to be the first to want those base classes. If the
source names `Run`, the typer has computed them already, and nothing goes
wrong. But the checker also looks at types the source never names: to give
`new Driver` its capture set, it looks at the type of every field of `Driver`.

The compiler has this shape. `dotty.tools.dotc.Run` extends `ImplicitRunInfo`
and `ConstraintRunInfo`, each of which has `Run` for its self type. Since
`interactiverun`, `InteractiveDriver` has a field of type `Run`, so
capture-checked code could not make one. Soundness's
`harlequin.Shim.scala`, which highlights source with the interactive compiler,
is such code:

```scala
val driver = new InteractiveDriver(settings, CachedLogicalPackage.none)
```

The fault is upstream's, and older than that field: the reproduction fails on
`scala/scala3` 3.9.0 and 3.10.0.

## How to reproduce it

[`repro/`](repro/README.md) has the two sources. `Lib.scala`, compiled without
capture checking, has the classes above and

```scala
class Driver:
  val run: Run | Null = null
```

and `Use.scala`, compiled against it:

```scala
import language.experimental.captureChecking

object Use:
  def driver: lib.Driver = new lib.Driver
```

It does not happen when both are compiled in one run, or when `Lib.scala` was
capture checked too, since `Setup` then treats `Info` differently; nor when
`Info` has no self type. An argument of the self type does as the self type
itself does: `self: Holder[Run] =>`, where `Run` extends `Holder[Run]` and
`Info`.

## The solution

The base classes of a class do not depend on its self type, so the self type
need not be mapped while a denotation is being made. A class info can hold its
self type as a type or as a *self symbol*, whose info is the type; the typer
uses a symbol, completed later, for a class it is still typing. `fluidify` now
does the same, in `compiler/src/dotty/tools/dotc/cc/Setup.scala`:

```scala
case cinfo: ClassInfo =>
  val cls = cinfo.cls
  val givenSelf = cls.givenSelfType
  if !givenSelf.exists || cls.is(Module) then cinfo
  else
    val completer = new LazyType:
      def complete(denot: SymDenotation)(using Context): Unit =
        denot.info = inContext(ctx.withPhase(thisPhase).withOwner(cls)):
          (new Fluidify).selfType(givenSelf)
    val level = ctx.nestingLevel
    val selfSym = inContext(ctx.withPhase(thisPhase.next)):
      newSymbol(cls, selfName, SelfSymFlags, completer, coord = cls.coord,
        nestingLevel = level)
    cinfo.derivedClassInfo(selfInfo = selfSym)
```

The self type is mapped exactly as before, at the same phase, but when
something first asks for it; by then the base classes which asked for the
denotation are complete. Three details:

- The symbol is made as of the phase after `Setup`'s, which is where the new
  denotation begins, so that it is not itself transformed by `Setup`.
- Its nesting level is read before the phase is changed, since reading it at
  the later phase would ask for the class's denotation there, which is the one
  being made.
- A class with no self type keeps its denotation, as before. So does a module
  class or a package, whose self type is the module's own reference, in which
  there is nothing to map.

Upstream's capture-checking tests (918 files and directories, with
`-Ycheck:all`) give the same result with the change as without it.
