import scala.language.experimental.inlineTraits
import scala.language.experimental.specializedTraits
import scala.specialize.Specialized

inline trait Keys[K: Specialized]:
  def defines(key: K): Boolean

inline trait Table[K: Specialized, V: Specialized] extends Keys[K]:
  def defines(key: K): Boolean = true

object Lib:
  val table: Any = new Table[Int, Float] {}

  inline def defines[K: Specialized, V: Specialized](value: Any, key: K): Boolean =
    (value: @unchecked) match
      case table: Table[K, V] => table.defines(key)
      case _                  => false
