# Reproduction: warmretains

A library, and a driver which uses the compiler as a library, so it is compiled
against the compiler's own jar and run with the compiler on the classpath:

    scalac -d . lib.scala
    scalac -cp <scala3-compiler.jar> -d . Warm.scala
    java -cp .:<the compiler's classpath> Warm -usejavacp

`Warm` compiles `Checked` — which capture checking must reject — alone in a new
compiler, and then in two others, each of which has first compiled, in a run of
its own, a source without capture checking.

With the patch, each reports what the new compiler does:

```
alone: Found:    lib.Box^{tactic}
after nothing of lib: Found:    lib.Box^{tactic}
after keep: Found:    lib.Box^{tactic}
a warm compiler agrees
```

Without it — upstream 3.9.0 and later — the run which referred to `keep` has
taken the capture set out of its result type:

```
after keep: Found:    (tactic : lib.Tactic)
a warm compiler differs after keep
```

(With [warmsetup](../../warmsetup/warmsetup.md) and not this patch, that line
is `after keep: no error`.)
