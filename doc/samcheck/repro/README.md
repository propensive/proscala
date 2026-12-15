# Reproduction: samcheck

Three files, each a lambda for a single-abstract-method trait which breaks a
promise the trait's method makes. Compile each on the JVM:

```
scalac -Zcheck-sam-closures -d . Result.scala
scalac -Zcheck-sam-closures -d . Hidden.scala
scalac -Zcheck-sam-closures -d . Root.scala
```

Without the patch (or without the flag) all three compile, though each is
rejected under `-scalajs`, and when the lambda is written out as an anonymous
class.

With the flag, each is rejected as it is there:

```
Result.scala   Found: () ->{cell} Int   Required: () -> Int
               Note that capability `cell` cannot flow into capture set {}.
Hidden.scala   Separation failure: method wrap's result type Box^ hides parameter cell.
Root.scala     Type variable self of trait Maker cannot be instantiated to Cell^
               since that type captures the root capability `any`.
```
