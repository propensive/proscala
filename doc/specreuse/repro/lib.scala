import scala.language.experimental.inlineTraits
import scala.language.experimental.specializedTraits
import scala.specialize.Specialized

inline trait Cell[K: Specialized, V: Specialized]:
  def first(key: K, value: V): K = key

object Lib:
  val cell: Any = new Cell[Char, Float] {}
