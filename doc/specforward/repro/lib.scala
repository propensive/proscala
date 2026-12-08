import scala.language.experimental.inlineTraits
import scala.language.experimental.specializedTraits
import scala.specialize.Specialized

inline trait Cell[K: Specialized, V: Specialized]:
  def first(key: K, value: V): K = key

object Lib:
  inline def make[K: Specialized, V: Specialized]: Any = new Cell[K, V] {}
  inline def forward[K: Specialized]: Any = make[K, Float]
