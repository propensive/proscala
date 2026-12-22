# Reproduction: selections on a binder whose type is an opaque intersection

`Slow.scala` matches a value of the opaque type
`Ast = (Str | Integer | Decimal | Bool | Empty | Sequence | Mapping | Absent.type) & caps.Pure`
against `Arr[?]`, and selects `size` on the binder twelve times. Two extension
methods are called `size`; one is generic, with a context bound. `Fast.scala` is
the same file with the alias as the plain union. Neither needs anything but the
standard library.

    scalac -experimental -Yprofile-enabled -d out Slow.scala
    scalac -experimental -Yprofile-enabled -d out Fast.scala

and read the `typer` line of each.

**With the patch** typer takes much the same time on both: 0.4 to 1.5s on
`Slow.scala`, 0.7s on `Fast.scala`.

**Without it** typer takes 12.3s on `Slow.scala` and 0.7s on `Fast.scala` (on
upstream `main` at `08768bb3bc`; the issue has 14.4s on Scala 3.8.1). Each
`xs.size` costs about a second.

`test.sh` compares the two times, since neither means much alone: with the patch
the first must be under four times the second, and without it over.

No flag enables the patch: it is always on.
