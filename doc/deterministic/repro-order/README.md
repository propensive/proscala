# Reproduction: deterministic (the order of the sources)

`Macro.names` puts the class symbols of a tuple's element types in a `Set`, and
expands to their names in the set's order. `Use.scala` calls it for eight
classes, defined in `Early.scala` and `Late.scala`.

```
scalac -Zdeterministic -d forwards  Macro.scala Early.scala Late.scala Use.scala
scalac -Zdeterministic -d backwards Use.scala Late.scala Early.scala Macro.scala
diff -r forwards backwards
```

With the flag, the two outputs are the same: the compiler puts the units in the
order of their paths, whatever order they are given in. Without it, upstream's
behaviour: symbols are numbered in the order of the units, a symbol's hash is
its number, and so `Use.names` is a different string in each —

```
Alpha Eta Theta Beta Gamma Zeta Epsilon Delta
Eta Theta Epsilon Zeta Gamma Alpha Beta Delta
```

`Use.scala` is suspended until the macro is compiled, so this also shows that
the resumed units keep the order.

`test.sh` is its executable form, run by `bin/proscala-test`.
