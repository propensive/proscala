# Reproduction: arraycapset

Three files, in two forms of the same error. None of the `-Z` flags is needed.

- `a.scala` — capture checking only; a method whose result is `Array[Byte]^`.
- `lib.scala` — capture checking **and** separation checking; an opaque alias
  `Arr` over `scala.Array`, an `inline def allocate` typed `Arr[Byte]^`, and an
  `inline def prefix` which calls it.
- `use.scala` — capture checking only; calls `lib.prefix`.

```
scalac -experimental -Ycc-new -d . a.scala
scalac -experimental -Ycc-new -d . lib.scala
scalac -experimental -Ycc-new -cp . -d . use.scala
```

Without the patch (upstream `main` from #27694 on), `a.scala` fails:

```
-- Error: a.scala:3:25 ---------------------------------------------------------
3 |def allocate(size: Int): Array[Byte]^ = new Array[Byte](size)
  |                         ^^^^^^^^^^^^
  |  Array[Byte] is a pure type, it makes no sense to add a capture set to it
```

`lib.scala` compiles, since under separation checking an array is a capability.
`use.scala` then fails at its call of `lib.prefix`, with an inline stack trace
leading to `allocate` in `lib.scala`:

```
-- Error: use.scala:4:56 -------------------------------------------------------
4 |def use(data: lib.Arr[Byte]): lib.Arr[Byte] = lib.prefix(data, 1)
  |                                              ^^^^^^^^^^^^^^^^^^^
  |lib$package$_this.Arr[Byte] is a pure type, it makes no sense to add a capture set to it
```

With the patch, all three compile.

The second form is the one that matters: the library is correct and compiles
cleanly, and the error appears only in a consumer which made a different choice
about separation checking. Adding `import language.experimental.separationChecking`
to `a.scala` or `use.scala` makes either compile without the patch.

How it was found: Soundness's WASI test guest, compiled without separation
checking, inlines Galilei's WASI filesystem backend, which is compiled with it
and allocates a mutable array in an inline method (propensive/proscala#88).
