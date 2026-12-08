# Executable form of README.md, run by bin/proscala-test.

with_feature() {
  compiles -experimental -d . holder.scala
  runs '^1 int$' . Test
}

without_feature() {
  fails_with 'Invalid interfaces in LHolder\$\$sp\$scala\$Int;: List\(LHolder;, LBase;\)' -experimental -d . holder.scala
}
