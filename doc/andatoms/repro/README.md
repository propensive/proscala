# Reproduction: `.nn` on a union with an object

`receive.scala` reads a value which is a `Packet`, the object `Termination` or
`null`, asserts with `.nn` that it is not `null`, and matches on it.

    scalac -Werror -Yexplicit-nulls -d . receive.scala
    scala -cp . run

**With the patch** it compiles without a warning, and prints `received -1`.

**Without it** the first case is reported as an `Unreachable case` (so `-Werror`
fails; without `-Werror` the case is removed), and the program fails:

    java.lang.ClassCastException: class Termination$ cannot be cast to class Packet

No flag enables the patch: it is always on.
