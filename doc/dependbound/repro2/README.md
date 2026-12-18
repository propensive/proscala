# Reproduction: dependbound, a lower bound

```
scalac -d . lower.scala
```

Capture checking is turned on by the import. Without the patch:

```
-- [E057] Type Mismatch Error: lower.scala:7:38
7 |  def a(x: (String, origin -> Any)) = x.self
  |                                      ^
  |Type argument (String, origin^ ->'s1 Any) does not conform to lower bound (x : (String, origin -> Any))
```

and, on an upstream from #27643 on, the same for `b`, where the method with the
bound is the standard library's inline `Tuple.apply`. With the patch the file
compiles.
