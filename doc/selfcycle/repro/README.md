# Reproduction: selfcycle

Two sources, compiled one after the other. `Lib.scala` is compiled without
capture checking; `Use.scala`, which is capture checked, makes an instance of a
class of it.

```
scalac -d . Lib.scala
scalac -cp . -d . Use.scala
```

Without the patch the second stops in `cc`:

```
error while rechecking new lib.Driver()
…
Exception in thread "main" dotty.tools.dotc.core.CyclicReference: Cyclic reference involving class Run
The error occurred while trying to compute the base classes of class Run
  which required to compute the base classes of class Run
```

With it, both compile. Upstream fails the same way, on 3.9.0 and 3.10.0.
