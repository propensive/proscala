//> using options -Zexplanation-givens

import Anything.given

trait Side
trait Figure:
  def name: String

object Side:
  given side: Side = new Side {}

object Figure:
  given square: Side => Figure = new Figure { def name = "square" }

// An `@internal.explanation` given is not a candidate: neither for what is sought, nor for
// what the instance found requires. Were `first` and `second` candidates, each search here
// would be ambiguous, or would find one of them ahead of the companion's instance.
def figure: Figure = summon[Figure]
def side: Side = summon[Side]
