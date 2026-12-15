# Reproduction: proxyskolem (a skolem in a capture set)

The third reproduction, beside [`repro/`](../repro/README.md) and
[`repro2/`](../repro2/README.md): the skolem of the proxy `summon` binds its argument to
reaches the capture set of the summoned value, where the capture checker
cannot name it.

`given.scala` summons a `Holder^{tactic, sink, caps.any}` from a given whose
result type depends on its two context parameters. Compile it with:

```
scalac -experimental -Ycc-new -language:experimental.separationChecking given.scala
```

`summon` is a `transparent inline` method, so Typer expands it, and binds its
argument `holder(using throwing[Any], sink)` to a proxy. Without the patch the
proxy records the skolems of the two arguments, which avoidance puts into the
type of the summoned holder (`Holder^{(?1 : Any), (?2 : Any), caps.any}`), and
capture checking stops with

```
Illegal capture reference: (?1 : Any)
```

followed by an `IllegalCaptureRef` exception. With the patch no skolem is
recorded in a capture-checked unit, and the file compiles.

This is the reproduction which still shows the problem from upstream #27643
on, where capture checking runs before the inliner: the two older ones go
through `inline` methods which are then expanded only after checking, and
compile there without the patch.
