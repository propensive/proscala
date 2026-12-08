# Reproduction: proxycap-opaquearg

Four files; each turns capture checking and separation checking on with
language imports. Compile the library, then each of the others against it:

    scalac -d out lib.scala
    scalac -cp out -d out direct.scala
    scalac -cp out -d out escape.scala
    scalac -cp out -d out fine.scala

`lib.scala` has an opaque type `Table` and, in its companion, a `Mutable` class
`Builder`, a method `build` which lends a `Builder^` to a block, and an inline
method `viaInline` which passes its block on to `build`. `direct.scala` and
`escape.scala` each store a closure over the builder in a variable which
outlives the block, and call it afterwards: the first through `build`, the
second through `viaInline`.

`direct.scala` is rejected by every compiler:

```
-- Error: direct.scala:9:4
  |Local any created in method $anonfun of parameter parameter table of method $anonfun leaks into capture scope of an enclosing function.
-- Error: direct.scala:8:29
  |Separation failure: the value assigned to val later refers to parameter table.
```

Without the patch — upstream 3.10.0 and later — `escape.scala` compiles. With
the patch it is rejected with the same two errors. `fine.scala`, which passes
blocks that keep the builder to themselves, compiles either way.

Delete the opaque type from `lib.scala` (make `Table` a class) and
`escape.scala` is rejected without the patch too.
