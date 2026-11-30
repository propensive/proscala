# Executable form of README.md, run by bin/proscala-test.
ZFLAG=-Zdistinct-unions

with_feature() {
  reports 'List\[Int\] and List\[String\] cannot be told apart at runtime' $ZFLAG -d . Indistinct.scala
  reports 'type (Text|Name) is opaque, and its values are those of String' $ZFLAG -d . Indistinct.scala
  reports 'element is abstract, and could be instantiated to a type with values of Opaques.Unset' $ZFLAG -d . Indistinct.scala
  reports 'Opaques.Unset is a member of the union already' $ZFLAG -d . Indistinct.scala
  # every one of these unions is distinct, or accepted: no warning at all
  compiles $ZFLAG -Werror -d . Distinct.scala
  # a method marked @distinct is checked where it is called: once here
  reports 'Marked.scala:19:.*' $ZFLAG -d . Marked.scala
  reports 'Opaques.Unset is a member of the union already' $ZFLAG -d . Marked.scala
  reports '^1 warning found' $ZFLAG -d . Marked.scala
}

without_feature() {
  # upstream forms every one of them without a word
  compiles -Werror -d . Indistinct.scala
  compiles -Werror -d . Distinct.scala
  # Stock Scala has no @internal.distinct (it lives in proscala-library), so
  # supply a stand-in. It sits on -cp, which comes after the compiler's own
  # classpath, so Proscala still resolves its real annotation.
  mkdir -p stub
  printf '%s\n' 'package scala.annotation.internal' \
    'final class distinct extends scala.annotation.StaticAnnotation' > stub/distinct.scala
  compiles -d stub stub/distinct.scala
  compiles -Werror -cp stub -d . Marked.scala
}
