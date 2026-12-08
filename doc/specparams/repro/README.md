# Reproduction: specparams

Three files, compiled with `-experimental`, the last two each in a run of its
own with the output of the first on its classpath:

    scalac -experimental -d lib lib.scala
    scalac -experimental -cp lib test.scala && scala -cp lib Test
    scalac -experimental -cp lib instance.scala && scala -cp lib Made

`lib.scala` has a specialized trait `Table[K, V]` which implements the
abstract method of its specialized supertrait `Keys[K]`, and an inline method
which tests a value for `Table[K, V]`. `test.scala` calls that method;
`instance.scala` makes a `Table[Int, Float]`.

Without the patch — upstream 3.10.0 and later — `test.scala` fails:

```
-- [E120] Naming Error: lib.scala:16:18
16 |      case table: Table[K, V] => table.defines(key)
   |                  ^
   |Name clash between inherited members:
   |def defines(key: K): Boolean in trait Keys at line 6 and
   |def defines(key: K): Boolean in trait Table at line 9
   |have the same type (key: Object): Boolean after erasure.
```

and `instance.scala` fails without a position:

```
unknown base type Keys[K] & Keys[Int] for ancestor trait Keys of class Table$impl$scala$Int$scala$Float
```

Compiled in one run with `lib.scala`, each compiles. With the patch each
compiles in its own run too, and prints `true`.
