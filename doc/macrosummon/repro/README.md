# Reproduction: an import whose only use is a macro's implicit search

`macros.scala` has a given, `backends.chosen`, and two macros which look for it
with `Expr.summon`: `probe` only reports whether it found one, and `fetch`
splices the instance it found. `use.scala` imports the given in four objects,
each of which needs the import: one calls `probe`, one `fetch`, and two, for
comparison, use `summon` and `compiletime.summonInline`. Neither file needs
anything but the standard library.

    scalac -d . macros.scala
    scalac -Wunused:imports -Werror -cp . -d . use.scala

**With the patch** the second command compiles, with no warning.

**Without it** two of the four imports are reported, those of `Probe` and
`Fetch`, and `-Werror` makes that a failure:

    -- [E198] Unused Symbol Warning: use.scala:2:18 --------------------------------
    2 |  import backends.chosen
      |                  ^^^^^^
      |                  unused import

Removing the import of `Probe` changes its `found` from `true` to `false`, and
removing that of `Fetch` stops the file compiling.

No flag enables the patch: it is always on.
