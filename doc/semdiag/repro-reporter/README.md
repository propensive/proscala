# Reproduction: semdiag, a reporter of the caller's

A program which compiles `bad.scala`, a type mismatch, through the compiler's
public entry point, as a build tool does: `Main.process(args, reporter,
callback)`, with a `SimpleReporter` of its own.

```
scalac -classpath <compiler jars> -d . Repro.scala
java -cp .:<compiler jars> Repro <scala-library.jar> supplied -Zsemantic-diagnostics
java -cp .:<compiler jars> Repro <scala-library.jar> none -Zsemantic-diagnostics
```

`supplied` passes the reporter, and prints what it was given:

```
errors received: 1
markers: yes
plain: Found:    (b2 : Box[String])
```

The error reaches the caller's reporter; the message the compiler made still
carries the markers the flag adds, for a tool which reads them; and
`Diagnostic.message` is the same text without them. No XML is printed.

Before the fix the flag replaced the caller's reporter with the XML reporter:
the program printed `errors received: 0`, and the `<diagnostic>` element went to the
process's standard error, where the caller was not looking.

`none` passes no reporter, and the error is printed as XML, as it is by
`scalac` ([`repro/`](../repro/)). Without the flag the caller's reporter gets
the error with no markers in it.
