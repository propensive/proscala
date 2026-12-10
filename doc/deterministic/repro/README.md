# Reproduction: deterministic (other compilations in the JVM)

`Verona.scala` has the wildcard export from [the feature doc](../deterministic.md),
and `Knot.scala` four by-name givens which need one another. `Harness.java`
compiles the two as a build tool would: in a JVM which is compiling four other
groups of sources on other threads at the same time.

```
java -cp "<compiler classpath>" Harness.java run1 -Zdeterministic
javap -p -cp run1 'demo.Mantua$'
```

With the flag, every run gives the same bytes, and `Mantua`'s forwarders are in
the order in which `Verona` declares them: `romeo`, `juliet`, `mercutio`, ….
Without it, upstream's output: the forwarders are in the order of their names'
identity hashes, which is another order each time the harness is run —

```
nurse romeo benvolio paris tybalt mercutio balthasar laurence escalus juliet capulet montague
balthasar tybalt montague capulet paris romeo mercutio benvolio juliet laurence nurse escalus
```

— on every upstream before #27767 (on `main`, in the 3.11 cycle), which sorts
them by name: from there on upstream gives one order every time, `balthasar`,
`benvolio`, `capulet`, …, but not the order of the declarations, which the flag
still gives —
though compiling `Verona.scala` alone, in a JVM which does nothing else, gives
one order every time. That is why a test which compiles twice in a quiet JVM
does not see this.

`test.sh` is its executable form, run by `bin/proscala-test` (it needs `javap`,
from the JDK): six runs of the harness, which must agree with the flag, and are
expected to differ without it.
