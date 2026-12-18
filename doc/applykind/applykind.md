# Read an untyped application's kind from its attachment alone

Stops an application which is typed more than once — as `total += f(x)` is — from being taken for one that passes its arguments to a leading `using` clause.

Always on: it only turns programs that upstream rejects into accepted ones.

## Context

Every application has a *kind*: `f(x)` is a regular application, `f(using x)`
passes `x` to a `using` clause. The parser records the kind as an attachment on
the untyped tree, and the typer reads it back (`applyKind`) to decide which
parameter clause the arguments fill.

Typed trees are under no obligation to keep the attachment, which went wrong
when a macro expansion was typed again. Upstream a6365f765c (*Make `applyKind`
work on typed trees*, August 2026) therefore gave `applyKind` a fallback: with
no attachment, an application is a `using` application if its function part has
the type of a method whose first clause is implicit.

The fallback assumes that a function part which has a type belongs to a typed
application. It need not. Typing an identifier does not copy it: the untyped
`Ident` is given its type in place. A selection on it is copied the first time
it is typed, since its qualifier changes from the untyped tree to the typed one;
but the second time the qualifier is already typed, nothing changes, and the
untyped `Select` is given its type in place too. From then on the untyped
application `cursor.grab(start)` has a function part of type
`(using held: Held)(start: Mark { type Form = held.type }): Int` — and no
attachment, because a regular application never had one.

Most applications are typed once. An argument of a compound assignment is typed
three times: `total += e` is tried as a call of a method `+=`, then with an
implicit conversion of `total`, and finally as `total = total + e`.

## Reproducing it

```scala
class Held
class Mark:
  type Form

class Cursor:
  inline def hold[result](inline action: Held ?=> result): result = action(using new Held)
  def mark(using held: Held): Mark { type Form = held.type } = new Mark { type Form = held.type }
  def grab(using held: Held)(start: Mark { type Form = held.type }): Int = 1

def compound(cursor: Cursor): Int =
  var total = 0
  cursor.hold:
    val start = cursor.mark
    total += cursor.grab(start)
  total
```

On the third typing `start` is passed to `grab`'s `using` clause, where a `Held`
is required. That mismatch is swallowed, being an error in a fallback; the
compiler then tries the whole block again without its context parameter, and
what it reports in the end is the failure of the first attempt:

```
-- [E008] Not Found Error: compound.scala:13:10
13 |    total += cursor.grab(start)
   |    ^^^^^^^^
   |    value += is not a member of Int - did you mean Int.!=? or perhaps Int.<=?
```

Writing `total = total + cursor.grab(start)`, binding the call to a `val` first,
passing the `Held` explicitly, or moving the `using` clause after the ordinary
one all compile. Scala 3.10.0 compiles the file; 3.10.1-RC1 and everything
since does not.

Soundness met it in a benchmark of its `Cursor`, whose `hold`, `mark` and `grab`
have these shapes: `acc ^= cursor.grab(start, cursor.mark).length`.

## Solution

In `Trees.Apply.applyKind`, the fallback is taken only by an application which
itself has a type:

```scala
def applyKind(using Context): ApplyKind =
  if hasAttachment(untpd.KindOfApply) then
    attachment(untpd.KindOfApply)
  else if !hasType then
    ApplyKind.Regular
  else
    val funTpe = fun.typeOpt
    if funTpe.exists && funTpe.widen.stripPoly.isImplicitMethod then ApplyKind.Using
    else ApplyKind.Regular
```

An untyped application says what it is by its attachment alone, as it did before
a6365f765c; a typed one, including the retyped macro expansion that commit was
for, still takes its kind from its function part. `tests/pos/i26847.scala`, the
test of the upstream change, still compiles.

The patch adds `tests/pos/opassign-leading-using.scala`.

## Upstream

Introduced by a6365f765c, part of scala/scala3 #26854, which is on `main` and in
every release from 3.10.1-RC1; the patch is `needed-from` that commit. Not
reported upstream at the time of writing.
