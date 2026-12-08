//> using options -experimental

import scala.language.experimental.inlineTraits
import scala.language.experimental.specializedTraits
import scala.specialize.Specialized

inline trait Cell[K: Specialized, V: Specialized](k: K, v: V):
  def key: K = k
  def value: V = v

trait Maker[K]:
  def make(key: K): Any

object Lib:
  inline def make[K: Specialized, V: Specialized](key: K, value: V): Cell[K, V] = new Cell[K, V](key, value) {}

  // A specialized type parameter forwarded beside a concrete type argument
  inline def forward[K: Specialized](key: K): Cell[K, Float] = make[K, Float](key, 1.5f)
  inline def twice[K: Specialized](key: K): Cell[K, Float] = forward[K](key)

  // No specialized type parameter of its own: expanded by the inliner, after the
  // specializations it needs were generated
  inline def masked(key: Int): Cell[Int, Float] = make[Int, Float](key, 4.5f)
  inline def remasked(key: Int): Cell[Int, Float] = masked(key + 1)

  inline given maker: [K: Specialized] => Maker[K] = new Maker[K]:
    def make(key: K): Any = Lib.make[K, Float](key, 2.5f)

// A call in the body of an inline trait, which a later run inlines too
inline trait Holder[V: Specialized]:
  def hold(key: Int, value: V): Cell[Int, V] = Lib.make[Int, V](key, value)
  def held(key: Int): Cell[Int, Float] = Lib.make[Int, Float](key + 1, 3.5f)
