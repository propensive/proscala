package app

enum Reason(val number: Int):
  case OutOfRange extends Reason(1)
  case Unknown extends Reason(2)
