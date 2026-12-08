# Reproduction: specforward

Two files, compiled in two runs with `-experimental`, the second with the
output of the first on its classpath:

    scalac -experimental -d lib lib.scala
    scalac -experimental -cp lib use.scala && scala -cp lib Test

`lib.scala` has a specialized trait `Cell[K, V]`, an inline method `make` which
makes one, and an inline method `forward[K: Specialized]` which calls
`make[K, Float]`. `use.scala` calls both.

Without the patch — upstream 3.10.0 and later — the second run fails:

```
-- [E007] Type Mismatch Error: use.scala:3:18
3 |  val forwarded = Lib.forward[Char]
  |                  ^^^^^^^^^^^^^^^^^
  |                  Found:    (evidence$1 : Specialized[K])
  |                  Required: Specialized[Char]
```

Compiled in one run, the two files compile. With the patch the second run
compiles as well, and the program prints `true`: the forwarded call makes the
same class as the direct one.
