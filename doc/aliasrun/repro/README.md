# Reproduction: aliasrun

Four files. `base.scala` and `lib.scala` are a library, compiled first; the
other two are compiled together, against it. All with

    F="-language:experimental.captureChecking"

    scalac $F -d lib base.scala lib.scala
    scalac $F -cp lib -d app macro.scala use.scala    # stops the compiler without the patch

`lib.scala` has two opaque types in one package, `Optional` and `Other`;
`Optional`'s alias names an opaque type of another package, `base.Text`.
`macro.scala` defines a macro and uses `Other`. `use.scala` calls the macro,
so it is suspended until `macro.scala` has been compiled and is compiled in a
second run, and it is the first to use `Optional`.

Without the patch — upstream `main` from #27730 on — the second run stops the
compiler:

```
error while rechecking count against lib.Optional[Int]
...
java.lang.AssertionError: assertion failed: denotation module class base$package$ invalid in run 2. ValidFor: Period(3.1-14)
```

With it both files compile. Before #27730 they compile without it too.
