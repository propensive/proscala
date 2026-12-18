# Reproduction: applykind

```
scalac -d . compound.scala
```

Without the patch, on an upstream from a6365f765c on (3.10.1-RC1 and later):

```
-- [E008] Not Found Error: compound.scala:14:10
14 |    total += cursor.grab(start)
   |    ^^^^^^^^
   |    value += is not a member of Int - did you mean Int.!=? or perhaps Int.<=?
```

With the patch the file compiles, as it does on Scala 3.10.0.

`grab` has a leading `using` clause and a parameter whose type depends on it;
the call is the argument of a compound assignment, which types it three times.
On the third, the untyped call's function part has been given its type, and
`start` is passed to the `using` clause.
