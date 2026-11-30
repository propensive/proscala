import scala.annotation.internal.distinct

object Opaques:
  opaque type Unset = Null
  val Unset: Unset = null

import Opaques.*

@unchecked type Optional[value] = Unset | value

// Sound or not according to `value`: accepted here, by the alias, and checked
// at each call.
@distinct def probe[key, value](map: Map[key, value], index: key): Optional[value] =
  if map.contains(index) then map(index) else Unset

def present = probe(Map(1 -> "one"), 1)

// `Optional[Optional[Int]]`: a missing key, and a key mapped to `Unset`, are one answer.
def collapsed = probe[Int, Optional[Int]](Map(1 -> Unset), 1)

// Still abstract: the question passes to whoever calls `generic`.
def generic[value](map: Map[Int, value]) = probe(map, 1)
