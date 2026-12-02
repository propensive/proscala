# Executable form of README.md, run by bin/proscala-test.
ZFLAG=-Zdeterministic

# both <option>...: the library, then app/Use.scala twice with the same
# arguments: in the source root (into `here`) and in a directory beneath it
# (into `there`)
both() {
  root="$(pwd -P)"
  mkdir -p library here there elsewhere
  compiles "$@" -sourceroot "$root" -d "$root/library" "$root/lib/Macro.scala"
  compiles "$@" -sourceroot "$root" -classpath "$root/library" -d "$root/here" "$root/app/Use.scala"
  cd elsewhere
  compiles "$@" -sourceroot "$root" -classpath "$root/library" -d "$root/there" "$root/app/Use.scala"
  cd "$root"
}

# paths <dir>: the source paths in the TASTy of `Use`
paths() { strings "$1/demo/Use.tasty" | grep '\.scala$' | tr '\n' ' ' | sed 's/ $//'; }

with_feature() {
  both $ZFLAG
  [ "$(paths there)" = "app/Use.scala lib/Macro.scala" ] || fail "unexpected source paths in the TASTy: $(paths there)"
  diff -r here there >/dev/null || fail "the output depends on the working directory: $(paths here) / $(paths there)"
}

without_feature() {
  both
  [ "$(paths here)" = "app/Use.scala lib/Macro.scala" ] || fail "unexpected source paths in the TASTy: $(paths here)"
  paths there | grep -q 'elsewhere/lib/Macro.scala' || fail "the working directory is not in the TASTy: $(paths there)"
}
