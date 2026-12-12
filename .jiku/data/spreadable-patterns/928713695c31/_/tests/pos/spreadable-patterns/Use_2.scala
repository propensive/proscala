//> using options -Zspreadable-varargs -experimental

import defs.*

def first[e](box: Box[e]): Option[e] = box match
  case Contents(head, _*) => Some(head)
  case Contents()         => None

def sum(box: Box[Int]): Int = box match
  case Labelled(_, a, b)     => a + b
  case Labelled(_, numbers*) => numbers.sum   // numbers: Seq[Int]

def last(text: String)(using Separator): String = text match
  case Split(_, last) => last
  case _               => ""

def middle(text: String): Seq[String] = text match
  case Parts(_, _, inner*) => inner
  case Parts(_, all*)      => all

def labels(box: Box[Int]): (String, Int) = (labelOf(box), lengthOf(box.label))

// nested, and bound
def nested(boxes: Box[Box[Int]]): Int = boxes match
  case Contents(whole @ Contents(n, _*), Labelled("two", m)) => n + m + whole.label.length
  case _                                                     => 0
