# Test each class of a caught union in the Scala.js back end

Makes a `catch` case for a union of exception classes catch, on Scala.js, the classes it names, where it caught every exception of their erased join.

Always on: the off state is a `catch` which means one thing on the JVM and another on Scala.js.

## Context

A `catch` case can name several exception classes at once, as a union:

```scala
try decode(input)
catch case _: (IndexOutOfBoundsException | NegativeArraySizeException) => truncated()
```

Until upstream #27294 (October 2026) the compiler took such a case for a
pattern match on the caught exception, and tested it against each class in
turn. That change made it one *catch case* instead, so that the JVM back end
can emit what `javac` emits for a Java multi-catch: one handler, listed in the
exception table once for each class.

A catch case holds a single type, and erasure replaces a union by the join of
its members: the most specific class they share. For the two above that is
`RuntimeException`. So `TryCatchPatterns` records the members before erasure,
in an attachment on the case, `SimpleMultiCatch`, and the JVM back end reads
them back:

```
// after erasure
catch { case _: RuntimeException => truncated() }

// the exception table of the method
from  to  target  type
   0   8      11  Class java/lang/IndexOutOfBoundsException
   0   8      11  Class java/lang/NegativeArraySizeException
```

## The problem

The Scala.js back end was not taught about the attachment. It has no exception
table: it compiles a `catch` to a chain of type tests on the caught value, and
it tested the type it found in the pattern, which is the join.

```js
if ((e instanceof $c_jl_RuntimeException)) { … } else { throw e; }
```

A case written for two unrelated exceptions therefore caught every
`RuntimeException`, silently, and only on Scala.js and WebAssembly. Nothing in
the source says so, and the same file is right on the JVM.

## How to reproduce it

[`repro/`](repro/README.md) has this, and a program which throws three
exceptions through it:

```scala
object Guard:
  def attempt(action: () => Unit): String =
    try
      action()
      "completed"
    catch case _: (IndexOutOfBoundsException | NegativeArraySizeException) => "caught"
```

```
scalac -scalajs -d . Guard.scala Repro.scala
```

Linked and run on Node, an `IllegalStateException` thrown by `action` is
reported as `caught`. On the JVM it leaves `attempt`, as it should.

## The solution

`JSCodeGen.genTryCatch` reads the attachment, as `BCodeSyncAndTry.genLoadTry`
does, and where a case has one it tests the exception against each member:

```scala
unionMembers(caseDef) match {
  case Some(members) =>
    // one test for each class of the union, and not one for their join
    val cond = members.map(genIsInstanceOf(exceptVar, _)).reduceLeft { (test, next) =>
      js.If(test, js.BooleanLiteral(true), next)(jstpe.BooleanType)
    }
    js.If(cond, bodyWithBoundVar, elsep)(resultType)
  ...
```

which is the code `a.isInstanceOf[A] || a.isInstanceOf[B]` compiles to. A case
which binds the exception (`case error: (A | B)`) still gives the variable the
join as its type, which is the type erasure gave every use of it; only the test
changes.

The back end also asks, for each `catch`, whether any case could catch a
JavaScript exception, a value thrown by JavaScript code which is not a
`Throwable`, and wraps the caught value if so. It asked the join, and
`RuntimeException` is a superclass of `JavaScriptException`, so the two-class
case above was compiled as if it could. Each member is now asked instead.

The patch applies from upstream #27294 on. Before it there is nothing to fix:
the case is a pattern match, which tests each class.

## Relevance to Soundness

It was found in Soundness's `hallucination`, whose WebP decoder reads past the
end of a truncated image and turns the two exceptions that can cause into an
error value:

```scala
catch case _: (IndexOutOfBoundsException | NegativeArraySizeException) => abort(…)
```

The body of that `try` also leaves early through a `boundary`, whose `Break`
is a `RuntimeException`. On Scala.js the handler caught the `Break`, and the
decoder reported a truncated image for input it had already rejected for
another reason. Soundness compiles every module for the JVM, Scala.js and
WebAssembly from one source, so a construct which changes its meaning with the
platform is a fault in all three.
