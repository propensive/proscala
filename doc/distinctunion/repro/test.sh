# Executable form of README.md, run by bin/proscala-test.
ZFLAG=-Zdistinct-unions

with_feature() {
  reports 'List\[Int\] and List\[String\] cannot be told apart at runtime' $ZFLAG -d . Indistinct.scala
  reports 'type (Text|Name) is opaque, and its values are those of String' $ZFLAG -d . Indistinct.scala
  reports 'element is abstract, and could be instantiated to a type with values of Opaques.Unset' $ZFLAG -d . Indistinct.scala
  reports 'Opaques.Unset is a member of the union already' $ZFLAG -d . Indistinct.scala
  # every one of these unions is distinct, or accepted: no warning at all
  compiles $ZFLAG -Werror -d . Distinct.scala
}

without_feature() {
  # upstream forms every one of them without a word
  compiles -Werror -d . Indistinct.scala
  compiles -Werror -d . Distinct.scala
}
