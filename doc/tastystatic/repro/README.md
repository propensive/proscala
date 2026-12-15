# Reproduction: tastystatic

Compile the enum for Scala.js, then recompile it from its TASTy:

```
scalac -scalajs -d a Reason.scala
scalac -scalajs -from-tasty -classpath a -d b a/app/Reason.tasty
```

Without the patch the second command stops in the Scala.js backend, with no
position:

```
Assignment to static member app.Reason$.OutOfRange not supported
```

and writes no `.sjsir` file. With the patch it compiles, and `b/app/` holds an
IR file for each class, as `a/app/` does.

The Scala.js library is on the classpath of the fork's `scalac`; with another
compiler, name `scala3-library_sjs1`, `scalajs-library` and
`scalajs-scalalib` on the classpath of both commands.
