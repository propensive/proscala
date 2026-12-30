# Reproduction: interactiverun

`Session.scala` is a driver which extends `InteractiveDriver`, as a language
server would, and a program which puts it through what the patch allows. Its
compiler is the interactive one with a phase of its own after the parser, which
says when a file has been parsed and fails when it is told to.

```
scalac -d . Base.scala Session.scala
java -cp .:<compiler jars> Repro 4000 <scala-library.jar>:<scala3-library.jar>
```

`Base.scala` is `InteractiveDriver` with the arguments it is constructed with;
before upstream #26776 they were different, and `BaseBefore.scala` takes its
place. The first argument is the number of definitions in the file it takes long to
type. It prints a line for each thing it checks, and stops at the first which
does not hold:

```
ok: the subclass's compiler made the run
ok: a short file finished without errors
ok: the long file finished without errors
the long file took 2512ms; cancelled, 193ms, of which 7ms after the cancellation
ok: the cancelled run says it was cancelled
ok: it returned promptly
ok: the file's trees are those of the run before
ok: the file's source is that of the run before
ok: the same file then finished without errors
ok: and its trees are new
of 60 runs cancelled at different moments, 60 were cancelled
ok: runs cancelled at any moment were cancelled or had finished
ok: and the file then finished without errors
unhandled exception while running parsed on /Slow.scala
ok: a run which met a fatal error says so
ok: and the file's trees are those of the run before
cancelled during an import suggestion: 1253ms, of which 33ms after the cancellation
ok: a run cancelled during an import suggestion says it was cancelled
ok: it returned promptly
done
```

Without the patch `Session.scala` does not compile: `InteractiveDriver` has no
`compile`, no `cancel` and no `Outcome`, and the `newCompiler` it inherits is
not what makes its compiler. So there is nothing to run against upstream's
compiler, and the spec has no `without_feature`.

The sixty runs are cancelled at different moments because what a cancelled run
does depends on where typing has got to. Without the patch's handling of it, about
one in fifty of them ends the program:

```
java.lang.Error: unexpected type.
	at dotty.tools.dotc.typer.Applications.handleUnexpectedFunType(Applications.scala:1606)
```

The last check is of the patch's change to import suggestions. With the rest of
the patch and without that change, the run fails there:

```
java.lang.AssertionError: assertion failed
	at dotty.tools.dotc.typer.ImportSuggestions.deepTest$1(ImportSuggestions.scala:221)
```
