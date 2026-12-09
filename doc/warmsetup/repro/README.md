# Reproduction: warmsetup

A library, and a driver which uses the compiler as a library, so it is compiled
against the compiler's own jar and run with the compiler on the classpath:

    scalac -d . lib.scala
    scalac -cp <scala3-compiler.jar> -d . Warm.scala
    java -cp .:<the compiler's classpath> Warm -usejavacp

`Warm` compiles `Checked` — which capture checking must reject — alone in a new
compiler, and then in three others, each of which has first compiled, in a run
of its own, a source without capture checking.

With the patch, each reports what the new compiler does:

```
alone: Capability `contextual$1` outlives its scope: it leaks into outer capture set 's1 which is owned by value later.
after nothing of lib: Capability `contextual$1` outlives its scope: …
after safely: Capability `contextual$1` outlives its scope: …
after parse: Capability `contextual$1` outlives its scope: …
a warm compiler agrees
```

Without it — upstream 3.9.0 and later — what the earlier run used decides:

```
after nothing of lib: Capability `contextual$1` outlives its scope: …
after safely: no error
after parse: Found:    (contextual$1 : lib.Tactic); Capability `contextual$1` outlives its scope: …
a warm compiler differs after safely, parse
```
