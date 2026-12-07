# Reproduction: anonrecheck

Two files, each compiled on its own with `-experimental`. Both turn capture
checking on with a language import.

    scalac -experimental anon.scala
    scalac -experimental make.scala

`anon.scala` makes an anonymous class of a specialized trait, `new A[Int](2) {}`,
beside a named class of the same trait. `make.scala` makes one in an inline
method, at the method's own type parameter, and calls it.

Without the patch — upstream 3.10.0 and later — both fail in capture checking
(3.10.1 reports the second where `make` is called, as `def head: Int`, rather
than at its definition):

```
-- [E231] Declaration Error: anon.scala:11:18
11 |  val anonymous = new A[Int](2) {}
   |                  ^
   |object creation impossible, since def foo: Int in trait A in object Lib is not defined
```

```
-- [E231] Declaration Error: make.scala:12:50
12 |  inline def make[T: Specialized](x: T): Vec[T] = new Vec[T](x) {}
   |                                                  ^
   |object creation impossible, since def head: T in trait Vec in object Vectors is not defined
```

With the patch both compile, and `Test` in `make.scala` prints

    3 Vectors$$Vec$impl$scala$Int

Delete the `captureChecking` import from either file and it compiles without the
patch too.
