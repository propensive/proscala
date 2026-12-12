//> using options -Zspreadable-varargs -experimental

import defs.*

def first[e](box: Box[e]): Option[e] = box match
  case Contents(head, _*) => Some(head)
  case Contents()         => None

def sum(box: Box[Int]): Int = box match
  case Labelled(_, a, b)     => a + b
  case Labelled(_, numbers*) => numbers.sum
  case _                     => -1

def last(text: String)(using Separator): String = text match
  case Split(_, last) => last
  case _               => "none"

def middle(text: String): Seq[String] = text match
  case Parts(_, _, _, inner*) => inner
  case Parts(_, all*)         => all

@main def Test =
  given Separator = Separator('/')
  assert(first(Box("a", Series(1, 2))) == Some(1))
  assert(first(Box("a", Series[Int]())) == None)
  assert(sum(Box("a", Series(1, 2))) == 3)
  assert(sum(Box("a", Series(1, 2, 3))) == 6)
  assert(sum(Box("", Series(1, 2, 3))) == -1)
  assert(last("a/b") == "b")
  assert(last("") == "none")
  assert(middle("a.b.c.d") == List("c", "d"))
  assert(middle("a") == List("a"))
  // the collection is converted once for each time its extractor is tried
  val before = Chain.spreads
  middle("a.b.c")
  assert(Chain.spreads == before + 1, Chain.spreads - before)
  middle("a")
  assert(Chain.spreads == before + 3, Chain.spreads - before)
  assert(labelOf(Box("x", Series(1))) == "x")
  assert(labelOf(Box("x", Series[Int]())) == "empty")
  assert(labelOf(Box("", Series(1))) == "unlabelled")
  // a selector which is not known to be a `Box`: its element type is bound by the pattern
  assert(size(Box("a", Series(1, 2))) == 2)
  assert(size("a") == -1)

def size(value: Any): Int = value match
  case Contents(elements*) => elements.length
  case _                   => -1
