//> using options -Zgatherable-patterns -Zspreadable-varargs -experimental

// The rest of a sequence bound by name is, under `-Zgatherable-patterns`, a pattern whose
// function is the `apply` of the closure which gathers it, and no extractor: the capture
// checker, which rechecks patterns, must take it for what it is.

import scala.collection.immutable as sci

final class Bag[element](val elements: sci.List[element])

given bagIsSpreadable: [element, bag <: Bag[element]]
=>  ( Spreadable[bag] { type Out = sci.LinearSeq[element] } ) =
  new Spreadable[bag]:
    type Out = sci.LinearSeq[element]
    def spread(value: bag): sci.LinearSeq[element] = value.elements

given bagGatherable: [element] => (Gatherable[element] { type Out = Bag[element] }) =
  new Gatherable[element]:
    type Out = Bag[element]
    def gather(elements: sci.Seq[element]): Bag[element] = Bag(elements.toList)

final class Call(val function: String, val arguments: Bag[Int])

object Call:
  def unapplySeq(call: Call): (String, Bag[Int]) = (call.function, call.arguments)

def named(call: Call): Int = call match
  case Call(function, arguments*) => arguments.elements.length

def wildcard(call: Call): Int = call match
  case Call(function, _*) => 0
