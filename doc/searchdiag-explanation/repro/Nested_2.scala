//> using options -Zexplanation-givens

import Givens.given

trait Absent
trait Holder

object Holder:
  given held: Absent => Holder = new Holder {}

// The explanation is asked for once, for the type which was sought, whichever
// requirement of whichever candidate was not met.
def nested = summon[Holder] // error
