# Reproduction: tastyoptions, files which disagree

`Show.scala` is compiled with explicit nulls and `Plain.scala` without, and both
are then recompiled from TASTy in one run:

```
scalac -Yexplicit-nulls -d a Show.scala
scalac -d p Plain.scala
scalac -from-tasty -d b -classpath a:p a/app/Show.tasty p/app/Plain.tasty
```

Explicit nulls is a setting of the run, so no value of it compiles both files as
they were compiled. With the patch the third command says so:

```
The TASTy files were compiled with different values of -Yexplicit-nulls: off in p/app/Plain.tasty, on in a/app/Show.tasty.
A run has one value for all its files: recompile them in separate runs, or give -Yexplicit-nulls explicitly.
```

Given `-Yexplicit-nulls` or `-Yexplicit-nulls:false`, it compiles both with
that. Stock Scala compiles both without explicit nulls and says nothing, and
`Show` is then not the class it was (see `repro-nulls`).
