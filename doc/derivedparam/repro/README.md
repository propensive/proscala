# Reproduction: derivedparam

`defs.scala` declares a method whose result reads its parameter, and has an
overload:

```scala
object View:
  def apply(ref: Ref^{any.rd}): View^{ref.rd} = new View(() => ref.get)
  def apply(width: Int): View = new View(() => width)
```

`use.scala` and `fill.scala` each call it, and are compiled with `defs.scala`
in one run, in both orders. No flags are needed: the sources enable capture
checking and separation checking themselves.

```
scalac -d a defs.scala use.scala
scalac -d b use.scala defs.scala
scalac -d c defs.scala fill.scala
scalac -d d fill.scala defs.scala
```

**`use.scala`** ascribes the result the type it should have,
`val view: View^{ref.rd} = View(ref)`. Without the patch it compiles only when
it is given first; after `defs.scala` the result still names the parameter of
`apply`, not the argument:

```
-- [E007] Type Mismatch Error: use.scala:6:32
6 |  val view: View^{ref.rd} = View(ref)
  |                            ^^^^^^^^^
  |     Found:    View^{ref.rd}
  |     Required: View^{ref².rd}
  |
  |     where:    ref  is a reference to a value parameter
  |               ref² is a parameter in method use
```

**`fill.scala`** makes a `Form` over the view and has it write to `ref`, which
the view reads: a separation failure. Without the patch it is reported only
when `fill.scala` is given first; after `defs.scala` the view's capture set
says nothing of `ref`, and the call is accepted.

```
-- Error: fill.scala:8:18
8 |  Form(view).fill(ref)
  |                  ^^^
  |Separation failure: argument of type  (ref : Ref^)
  |to method fill: (source: Ref^): Unit
  |…
  |  Footprint set of function prefix      : {view, ref.rd}
  |  The two sets overlap at               : {ref}
```

With the patch `use.scala` compiles, and `fill.scala` is rejected, in both
orders. Upstream's compilers behave as described from 3.9.0 on (3.9.0 and
3.10.1 were tried).

Remove the second `apply` and both orders agree without the patch too: only an
overloaded method is looked up in the way which goes wrong.
