# Reproduction: deterministic (jars)

```
scalac -Zdeterministic -d first.jar Pair.scala
scalac -Zdeterministic -Ybackend-parallelism:4 -d second.jar Pair.scala
cmp first.jar second.jar
```

With the flag, the two jars are the same file: the manifest first, then every
entry in the order of its name, each with the time of `SOURCE_DATE_EPOCH`, or
the start of 2010 if that is not set. Without it, upstream's output: the entries
are in the order in which they were written — that in which the backend's
threads finished them, with `-Ybackend-parallelism` — each with the time at
which it was written, so two jars written seconds apart differ.

`test.sh` is its executable form, run by `bin/proscala-test` (it needs `unzip`).
