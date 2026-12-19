# Reproduction: aliaspath

```
scalac -d . brand.scala
```

Capture checking and separation checking are turned on by the imports. Without
the patch both lines of `test` fail:

```
-- [E007] Type Mismatch Error: brand.scala:16:13
16 |  iterate(s)(o => s.put(o))
   |             ^^^^^^^^^^^^^
   |Found:    (o: Ord{type Form = (s : S^)}) ->{s} Unit
   |Required: Ord{type Form = S^{s}} ->'s1 Unit
   |
   |Note that S^{s} does not conform to (s : S^) because S^{s} is boxed but (s : S^) is not.
```

With the patch the file compiles. (`iterate` takes its lambda with a capture set
parameter, so that the lambda and the first argument may both use `s`; that
relies on `capsetuse`.)
