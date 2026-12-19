# Reproduction: proxyskolem (a type member of an unstable argument)

The fourth reproduction, beside [`repro/`](../repro/README.md),
[`repro2/`](../repro2/README.md) and [`repro-given/`](../repro-given/README.md).
It shows the case the patch must *leave alone* from upstream #27643 on: a
skolem which is needed, and which capture checking can read.

`alias.scala` reads a `Data` — an alias of `Array[Byte]^{}`, an array nothing
may write to — out of a map, through a `transparent inline` method whose result
type is a type member of its context argument, `app.Result`. Compile it with:

```
scalac alias.scala
```

The context argument is `App.map[String, Data]`, which is not a stable path, so
Typer types the call as `?1.Result | Null`, and the inliner binds the argument
to a proxy. Upstream records the skolem on the proxy, and the expansion keeps
the type `?1.Result`, which is `Data`. The patch as it was until upstream
#27643 recorded no skolem in a capture-checked unit: avoidance then widened
`app$proxy.Result` to its bound and then to what the argument's type says of
it, a bare `Array[Byte]`, which capture checking reads as an array which may be
written to:

```
Found:    Array[Byte]^{any.rd}
Required: Array[Byte]^{}
```

Upstream compiles the file, before #27643 and after; so does the patch as it
is from #27643 on, which leaves out only a skolem whose own type retains a
skolem. Before #27643 the patch, which is still what it was there, compiles the
file too, because an inline call was then checked only once it was expanded.

That is upstream from 3.10 on. Upstream 3.9 rejects the file itself, with the
same mismatch (3.9.0 does), so the test is skipped there.
