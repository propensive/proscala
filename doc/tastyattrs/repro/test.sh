# Executable form of README.md, run by bin/proscala-test.

F="-experimental -language:experimental.captureChecking"

setup() {
  mkdir -p a b
  compiles $F -d a Box.scala
}

with_feature() {
  setup
  if upstream_has ee3246d66707bd1338983569cacd7425515c74e0; then
    # Upstream #27643: capture checking no longer keeps a given alias cached, so
    # the unit is compiled to the same code from source and from TASTy, without
    # the patch.
    runs '^uncached$' a app.Show
    compiles -experimental -from-tasty -d b -classpath a a/app/Box.tasty a/app/Show.tasty
    runs '^uncached$' b app.Show
    return
  fi
  runs '^cached$' a app.Show
  compiles -experimental -from-tasty -d b -classpath a a/app/Box.tasty a/app/Show.tasty
  runs '^cached$' b app.Show
}

without_feature() {
  setup
  # Stock Scala uncaches the alias from source too: what it shows is only that the
  # recompilation does not keep a cached alias, as the fork without the patch did not.
  compiles -experimental -from-tasty -d b -classpath a a/app/Box.tasty a/app/Show.tasty
  runs '^uncached$' b app.Show
}
