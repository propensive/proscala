# Executable form of README.md, run by bin/proscala-test.

with_feature() {
  compiles -d . macro.scala
  compiles -cp . -d . use.scala
  runs 'List\(\) \(Some\(x\),List\(x\)\)' . Test
  fails_with 'requires a given scala\.quoted\.Type\[T\]' -d . inside.scala
  # a given which converts to a witness serves as one
  mkdir -p viewed
  compiles -d viewed viewed.scala
  compiles -cp viewed -d viewed useviewed.scala
  runs 'List\(\)' viewed TestViewed
}

without_feature() {
  fails_with 'Reference to T within quotes requires a given scala\.quoted\.Type\[T\] in scope' -d . macro.scala
  mkdir -p viewed
  fails_with 'Reference to T within quotes requires a given scala\.quoted\.Type\[T\] in scope' -d viewed viewed.scala
}
