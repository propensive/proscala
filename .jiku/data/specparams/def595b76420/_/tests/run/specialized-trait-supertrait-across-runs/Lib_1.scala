//> using options -experimental

import scala.language.experimental.inlineTraits
import scala.language.experimental.specializedTraits
import scala.specialize.Specialized

inline trait Keys[K: Specialized]:
  def defines(key: K): Boolean

trait Values[V]:
  def value: V

// `K` is specialized and `V` is not: both are named in the parents
inline trait Table[K: Specialized, V](v: V) extends Keys[K], Values[V]:
  def defines(key: K): Boolean = true
  def value: V = v

inline trait Pairs[K: Specialized, V: Specialized] extends Keys[K]:
  def defines(key: K): Boolean = false

object Lib:
  val pairs: Any = new Pairs[Int, Float] {}

  inline def defines[K: Specialized, V: Specialized](value: Any, key: K): Boolean =
    (value: @unchecked) match
      case pairs: Pairs[K, V] => pairs.defines(key)
      case _                  => true
