package demo

import scala.quoted.*

object Macro:
  transparent inline def ordering: Ordering[Int] = ${ orderingMacro }

  def orderingMacro(using Quotes): Expr[Ordering[Int]] =
    '{ scala.compiletime.summonInline[Ordering[Int]].reverse }
