# Reproduction: javaobject

```
scalac -d . format.scala
```

Capture checking is turned on by the import. Without the patch each argument of
`String.format` is rejected:

```
-- [E007] Type Mismatch Error: format.scala:3:54
3 |def decimal(number: Int): String = String.format("%d", number)
  |                                                       ^^^^^^
  |                                                Found:    (number : Int)
  |                                                Required: Object^'s1
```

With the patch the file compiles. The parameter is Java's `Object...`, whose
element type a value type conforms to only while it is the alias the compiler
reads Java's `Object` as; the capture checker's setup had followed the alias.
