//> using options -Zexplanation-givens

import Givens.given

trait Shape:
  def name: String

object Shape:
  given square: Shape = new Shape { def name = "square" }

inline def shape: Shape = summon[Shape]

def shapeName: String = shape.name
