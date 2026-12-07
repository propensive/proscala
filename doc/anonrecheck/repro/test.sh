# Executable form of README.md, run by bin/proscala-test.

with_feature() {
  mkdir -p a b
  compiles -experimental -d a anon.scala
  compiles -experimental -d b make.scala
  runs '^3 Vectors\$\$Vec\$impl\$scala\$Int$' b Test
}

without_feature() {
  mkdir -p a b
  fails_with 'object creation impossible, since def foo: Int' -experimental -d a anon.scala
  # reported at `make` itself on main, and where it is called on 3.10.1
  fails_with 'object creation impossible, since def head: (T|Int)' -experimental -d b make.scala
}
