# Reproduction: selfref

```
scalac -d . self.scala
```

Capture checking is turned on by the import. Without the patch:

```
-- [E007] Type Mismatch Error: self.scala:10:32
10 |  def b(v: Form): Self = me2.dec(v)
   |                         ^^^^^^^^^^
   |                         Found:    (D^{D.this})#Self
   |                         Required: D.this.Self
```

and, on an upstream from #27643 on, the same for `a`, which goes through the
inline `me`. With the patch the file compiles.
