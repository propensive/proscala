# Reproduction: capsetuse

```
scalac -d . uses.scala
```

Capture checking and separation checking are turned on by the imports. Without
the patch each of the three calls which name `ref` in a capture set argument,
inferred or written, fails:

```
-- Error: uses.scala:15:10
15 |  val a = read(ref)
   |          ^^^^
   |Separation failure: Illegal access to {`any` of value ref} which is hidden by the previous definition
   |of value ref with type Ref^.
   |This type hides capabilities  {any}
```

With the patch the file compiles. `ref.set(a)`, between them, never failed: it
is an access through `ref` which the checker already knew for one.
