//> using options -experimental

import scala.language.experimental.inlineTraits
import scala.language.experimental.specializedTraits
import scala.specialize.Specialized

object Util:
  inline def twice(inline x: Int): Int =
    val y = x
    y + y

inline trait Base[K: Specialized]:
  def id(key: K): K = key

inline trait Cell[K: Specialized, V: Specialized](val init: K, size: Int) extends Base[K]:
  private var count: Int = size
  def first(key: K, value: V): K =
    count += Util.twice(size)
    val f = (k: K) => { count += 1; k }
    f(key)
  def describe: String =
    class Local(val n: Int)
    s"cell ${Local(count).n}"

object Outer:
  inline trait Table[K: Specialized, V: Specialized]:
    def defines(key: K): Boolean = true

  val table: Any = new Table[Int, Float] {}

  inline def defines[K: Specialized, V: Specialized](value: Any, key: K): Boolean =
    (value: @unchecked) match
      case table: Table[K, V] => table.defines(key)
      case _                  => false
