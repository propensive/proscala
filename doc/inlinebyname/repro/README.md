# Reproduction: inlinebyname

Two files, compiled in two runs; capture checking is turned on by the import in
each.

```
scalac -d out Lib.scala
scalac -classpath out -d out Use.scala
```

Without the patch, on an upstream from #27643 on, the second run fails:

```
-- [E007] Type Mismatch Error: Use.scala:7:8
7 |  cap.go()
  |  ^^^^^^^^
  |  Found:    () ?->{cap} Unit^
  |  Required: () ?-> Unit^
  |
  |  Note that capability `cap` cannot flow into capture set {}.
```

With the patch both runs succeed. `scalac -d out Lib.scala Use.scala`, in one
run, succeeds either way: the parameter's type is then taken from its type tree,
not from the method type which was pickled.

`Guard.apply` is an inline method with an `inline` by-name parameter; `use`
passes it a block which calls a method of the capability `cap`. Dropping
`inline` from the parameter, and keeping it on the method, makes the second run
succeed without the patch.

The patch adds the same two files as
`tests/pos-custom-args/captures/inline-byname-tasty/Lib_1.scala` and `Test_2.scala`.
