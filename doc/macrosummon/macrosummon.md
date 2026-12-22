# A macro's implicit search uses the import it finds

Stops `-Wunused:imports` reporting an import whose only use is an implicit search made by a macro, with `Expr.summon` or `Implicits.search`.

## Context

`-Wunused:imports` works from the typed tree. For each identifier it finds what
brought the name into scope, and an import which brought nothing in is
reported. A contextual argument is in the tree like any other, so an import
which is there for a `using` parameter counts as used, and so does one which
`compiletime.summonInline` needs: its search is made when the call is inlined,
and the check resolves what it finds at the call.

A macro can search too, through the quotes API: `Expr.summon[T]`, and
`Implicits.search` and `Implicits.searchIgnoring` beneath it. What it does with
the result is its own business. It may splice the instance into its expansion;
it may only ask whether one exists, and produce `true` or `false`; it may read
a type member or an annotation from what it found, and generate code which
never mentions it. In the last two cases the expansion has no reference to the
given at all. In the first it has one, but in code the check takes for the
macro's, not the user's, and does not resolve against the user's imports.

So the import was reported, every time, and the report was wrong in the worst
way: following it changes the program. Removing the import makes the search
fail, and the macro then produces something else, or an error.

[Soundness](https://soundness.dev) is full of such macros: a contextual value
chooses how generated code behaves, and the macro which generates the code
looks it up while it expands. Kaleidoscope's `r"…"` interpolator, for one,
compiles its pattern for whichever `Regex.Backend` is in scope:

```scala
import regexBackends.re2                 // "unused import"

val date = r"[0-9]{4}-[0-9]{2}"          // the macro looks for a Regex.Backend
```

Soundness's tests had 24 imports reported like this, none of which can be
removed. Without two of them everything still compiles, and a test fails.

## How to reproduce it

```scala
// macros.scala
import scala.quoted.*

trait Backend
object backends:
  given chosen: Backend = new Backend {}

object Macros:
  def probeImpl(using Quotes): Expr[Boolean] = Expr(Expr.summon[Backend].isDefined)

inline def probe: Boolean = ${Macros.probeImpl}
```

```scala
// use.scala
object Probe:
  import backends.chosen
  val found: Boolean = probe
```

Compiled with `-Wunused:imports`, an unpatched compiler says `unused import` of
`backends.chosen`. `found` is `true`; without the import it is `false`.
[`repro/`](repro/README.md) has the files, with a macro which splices what it
finds, and the two ordinary searches for comparison.

## The solution

The compiler now remembers what a macro's searches found, on the call which
ran the macro. Each inline call being expanded has a collector, which
`QuotesImpl` adds to when a search succeeds:

```scala
def search(tpe: TypeRepr): ImplicitSearchResult =
  val implicitTree = ctx.typer.inferImplicitArg(tpe, Position.ofMacroExpansion.span)
  ...
  recordFound(implicitTree)   // unless it is a SearchFailureType
```

When the call has been expanded, what was collected is attached to its
`Inlined` tree (`MacroExpansion.FoundImplicits`), and the unused check reads it
there:

```scala
override def transformInlined(tree: Inlined)(using Context): tree.type =
  if !tree.call.isEmpty then
    ...
    tree.getAttachment(quoted.MacroExpansion.FoundImplicits).foreach: found =>
      resolvingMacroImplicits = true
      try found.foreach(transformAllDeep)
      ...
```

Each tree found is resolved at the call as a contextual argument written there
would be: the import which brings it into scope is used, by name, by wildcard
or by type (`import backends.given Backend`), and so is a private or local
given. All of the tree counts, so a given found through another (`given needy:
Dep => Backend`) uses the imports of both.

Three decisions are worth knowing.

**Only an expansion which is kept marks anything.** The compiler expands some
calls only to try them: a transparent inline given is expanded while an
implicit search considers it, and if its macro fails, or another candidate
wins, the expansion is thrown away. A macro there may have found a given before
it failed, and that given was not used by anything. This is why the note is on
the tree and not made where the search happens: a tree which is discarded takes
its notes with it.

**A call inside another call's expansion tells the outer one.** In
`inline def nested = probe && true` the expansion of `probe` is the constant
`true`, which folding absorbs, `Inlined` tree and all. So an inline call also
passes what it found to the call whose expansion it is typed in — but only when
it is typed in that expansion's own typer state, and not in a trial inside it.

**A failed search marks nothing.** A macro which looks for a given and does not
find one used no import.

A given imported under another name (`import backends.chosen as mine`) is
found by a macro's search as by any other, and counts here. For an ordinary
`summon` upstream still reports such an import; that is a separate fault,
which this patch leaves alone.

The patch is always on: it only removes warnings which were wrong.
`tests/warn/unused-macro-summon` has each of the cases above, with those which
must still be reported.
