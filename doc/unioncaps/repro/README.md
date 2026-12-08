# Reproduction: unioncaps

Two files, one per gap. Compile each with no flags at all:

```
scalac repro.scala
scalac aliased.scala
```

The two `language.experimental` imports in each file are the entire
configuration, and both are needed: without `separationChecking` there is no
strict mutability and the files compile unpatched.

## `repro.scala`: the classifier of a union

Without the patch, compilation fails at the binding of `r`: the result of
`m()` carries a fresh capability, which classifies as `Any` rather than
`Unscoped` because the type is a union, so it cannot be re-absorbed at the
local binding:

```
-- [E007] Type Mismatch Error: repro.scala:6:13 --------------------------------
6 |    val r = m()
  |            ^^^
  |Found:    (Int | Array[Int])^{any.rd}
  |Required: (Int | Array[Int])^'s1
  |
  |Note that capability `any.rd` is not classified as trait Unscoped, therefore it
  |cannot flow into capture set 's2 of Unscoped elements.
```

With the patch, the file compiles. Replacing the union with a bare
`Array[Int]` makes the unpatched compiler accept the file — the union is the
discriminating trigger. Every upstream from 3.10.0 on shows this.

## `aliased.scala`: an empty capture set on a union

Here the members are declared `Array[Int]^{}` and `Array[Long]^{}` behind an
alias. Without the patch, the union loses the `^{}`, acquires a fresh
capability at each occurrence instead, and fails in the same way, at line 7.

Upstream #27730 (on `main`, in the 3.11 cycle) stopped `cc.Setup` mapping a
type twice, and from there on this file compiles unpatched; `repro.scala`
still fails. On 3.10.0, 3.10.1 and `release-3.10.2` both files fail.

`aliased.scala` is derived by reduction from jacinta's JSON representation
type (a wide primitive-and-array union); the same mechanism broke bitumen's
`Optional[Data]` (`Unset | Array[Byte]^{}`) at `TarBody.pull` in
`bitumen.Tarfile`, which does not reduce to a standalone file as cleanly.
