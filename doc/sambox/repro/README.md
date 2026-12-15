# Reproduction: sambox

Compile `repro.scala` **to Scala.js** with capture checking (on the JVM the
lambda stays a closure and the bug does not fire):

```
scalac -scalajs -language:experimental.captureChecking repro.scala
```

Without the patch, `ExpandSAMs` turns the lambda into an anonymous class
before capture checking and compilation fails with a spurious
"type mismatch / does not conform" error on the synthetic
`type Self = Handle` member.

With the patch, the file compiles. The snippet is extracted verbatim from
[the feature doc](../sambox.md).

From upstream #27643 (`ee3246d667`) the lambda is checked in place on every
platform, and without the patch the same file fails on the JVM as well, with
"capability `any²` cannot flow into capture set {any}"; the specification
compiles it both ways there.
