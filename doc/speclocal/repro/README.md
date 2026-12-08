# Reproduction: speclocal

Two files, each compiled with `-experimental` and run:

    scalac -experimental local.scala && scala Test
    scalac -experimental mixed.scala && scala Mixed

Each has an inline method with a `Specialized` type parameter. The one in
`local.scala` defines a local class of the specialized trait `Holder[T]` and
returns an instance; the one in `mixed.scala` returns an anonymous class of
`Holder[T]` and a second trait. The main method calls it at a primitive type
and reads `first`.

Without the patch — upstream 3.10.0 and later — `local.scala` compiles and the
program fails:

```
Exception in thread "main" java.lang.AbstractMethodError: Receiver class local$package$Local$1 does not define or inherit an implementation of the resolved method 'abstract int first()' of interface Holder$$sp$scala$Int.
```

`mixed.scala` fails in the same way, for `long first()`, on an upstream with
#27648 (on `main`, in the 3.11 cycle). Before that — 3.10.0, 3.10.1 and
3.10.2 — an anonymous class of a specialized trait could have no other parent,
and the file is refused.

With the patch, the programs print `9` and `7`.
