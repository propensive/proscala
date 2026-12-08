//> using options -experimental

import scala.language.experimental.inlineTraits
import scala.language.experimental.specializedTraits
import scala.specialize.Specialized

inline trait Cell[K: Specialized, V: Specialized](k: K, v: V):
  def key: K = k
  def value: V = v

object Lib:
  // the interface and the implementation class of Cell[Char, Float]
  val cell: Cell[Char, Float] = new Cell[Char, Float]('a', 1.5f) {}

  // the interface of Cell[Long, Float], and no implementation class
  def longs(cell: Cell[Long, Float]): Long = cell.key

object Nest:
  inline trait Box[T: Specialized](t: T):
    def unbox: T = t
  val box: Box[Int] = new Box[Int](7) {}
