# Reproduction: anykindcap, an inferred type argument

```
scalac -d . inferred.scala
```

Capture checking is turned on by the import. Without the patch:

```
-- [E007] Type Mismatch Error: inferred.scala:12:19
12 |  val t = need[Cap]
   |                   ^
   |Found:    Inv[Cap]
   |Required: Inv[Cap^{any}]
   |
   |Note that capability `any` cannot flow into capture set {}.
   |
   |The error occurred for a synthesized tree:  Inv.inv[Cap]
```

With the patch the file compiles. `need[Cap]` asks for an `Inv[Cap^{any}]`,
`Cap` being a capability class; the given `inv[T <: AnyKind]` is found with `T`
inferred, and an inferred argument for a parameter bounded by `AnyKind` was
made pure, as though the bound said so.
