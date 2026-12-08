# Executable form of README.md, run by bin/proscala-test.

F="-language:experimental.captureChecking"

with_feature() {
  mkdir -p lib app
  compiles $F -d lib base.scala lib.scala
  compiles $F -cp lib -d app macro.scala use.scala
}

# Upstream main from #27730 (ec90b73676) on. Before it the files compile, so this
# holds only against an upstream which has that change.
without_feature() {
  mkdir -p lib app
  compiles $F -d lib base.scala lib.scala
  fails_with 'denotation module class base\$package\$ invalid in run' $F -cp lib -d app macro.scala use.scala
}
