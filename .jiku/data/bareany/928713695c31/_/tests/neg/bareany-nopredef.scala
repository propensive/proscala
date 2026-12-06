//> using options -Zbare-any -experimental -Yno-predef

class Label

def identity(label: Label, other: Label | Null, text: String) =
  label eq label // error
  text ne text // error
  other eq label // error
