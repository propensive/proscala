package demo

trait Show[value]:
  def show(depth: Int): String

class Capulet
class Montague
class Prince
class Friar

// These need one another, round and round: the search for a `Show[Capulet]`
// ties the knots in a class which has a member for each of them.
object Show:
  given capulet: (montague: => Show[Montague], friar: => Show[Friar]) => Show[Capulet]:
    def show(depth: Int): String = if depth == 0 then "" else "Capulet " + montague.show(depth - 1) + friar.show(depth - 1)

  given montague: (capulet: => Show[Capulet], prince: => Show[Prince]) => Show[Montague]:
    def show(depth: Int): String = if depth == 0 then "" else "Montague " + capulet.show(depth - 1) + prince.show(depth - 1)

  given prince: (montague: => Show[Montague], prince: => Show[Prince]) => Show[Prince]:
    def show(depth: Int): String = if depth == 0 then "" else "Prince " + montague.show(depth - 1) + prince.show(depth - 1)

  given friar: (capulet: => Show[Capulet], friar: => Show[Friar]) => Show[Friar]:
    def show(depth: Int): String = if depth == 0 then "" else "Friar " + capulet.show(depth - 1) + friar.show(depth - 1)

object Knot:
  val show: Show[Capulet] = summon[Show[Capulet]]
