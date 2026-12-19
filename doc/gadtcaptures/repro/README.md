# Reproduction: gadtcaptures

```
scalac -d . detect.scala
```

Capture checking is turned on by the import. Without the patch the result of
the inline method is no longer the frozen type its instance names:

```
-- [E007] Type Mismatch Error: detect.scala
   |  b.value
   |  ^^^^^^^
   |Found:    Buf^{any.rd}
   |Required: Buf^{}
   |Note that capability `any.rd` cannot flow into capture set {}.
```

(An upstream from #27643 on, which checks the inline expansion itself, also
reports the cast: its type says `type Result = Buf^{}` and
`type Result = Buf^{any.rd}` at once.) With the patch the file compiles.
