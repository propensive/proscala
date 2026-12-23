//> using options -experimental

import scala.language.experimental.inlineTraits
import scala.language.experimental.specializedTraits
import scala.specialize.Specialized

inline trait Clash[K: Specialized]:
  def f(k: K): Int = 1
  def f(c: Char): Int = 2
