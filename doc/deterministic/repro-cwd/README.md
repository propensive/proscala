# Reproduction: deterministic (the working directory)

`lib/Macro.scala` has a transparent inline macro, whose expansion is quoted code
with positions in `lib/Macro.scala`. `app/Use.scala` calls it, so its TASTy names
both files. The library is compiled first, then `app/Use.scala` twice with the
same arguments, in two directories:

```
root="$(pwd -P)"
scalac -Zdeterministic -sourceroot $root -d $root/library lib/Macro.scala
scalac -Zdeterministic -sourceroot $root -classpath $root/library -d $root/here $root/app/Use.scala
cd elsewhere
scalac -Zdeterministic -sourceroot $root -classpath $root/library -d $root/there $root/app/Use.scala
```

With the flag, `here` and `there` are the same, and the TASTy of `Use` has the
path of the library's source as the library's own TASTy gave it,
`lib/Macro.scala`. Without it, upstream's behaviour: that path is resolved
against the working directory before it is made relative to the source root, so
the second compilation writes `elsewhere/lib/Macro.scala`, and `Use.tasty` and
`Use.class` differ.

(The source root is given as `pwd -P` gives it. Where the working directory is
reached through a symbolic link which `-sourceroot` does not name, as under
`/tmp` on macOS, upstream finds the path to be outside the source root and
leaves it alone.)

`test.sh` is its executable form, run by `bin/proscala-test` (it needs
`strings`).
