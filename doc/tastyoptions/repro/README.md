# Reproduction: tastyoptions

One file, which uses an experimental definition, so it compiles only in
experimental mode:

```
scalac -Zrecorded-options -experimental -d a Show.scala
scalac -from-tasty -d b -classpath a a/app/Show.tasty 'a/app/Show$package.tasty'
scala -classpath b app.Show                                       # preview
```

The second command gives none of the first's options. With
`-Zrecorded-options` the TASTy says that the file was compiled with
`-experimental` (`scalac -print-tasty a/app/Show.tasty` ends with an `Options`
section naming it), and the run from TASTy takes the option from it.

Without the flag in the first command — and with stock Scala — nothing is
recorded, and the second stops:

```
Experimental definition may only be used under experimental mode
```

until `-experimental` is given again.
