package app

import scala.quoted.*

object Macro:
  transparent inline def one(): Int = ${impl}
  def impl(using Quotes): Expr[Int] = '{1}

  def first(count: lib.Other): lib.Other = lib.other(count)
