//> using options -Zbare-equality

// neither `equals` nor `hashCode` may be overridden: equality and hashing are a
// typeclass's to define
class Point(val x: Int):
  override def equals(that: Any): Boolean = true // error
  override def hashCode: Int = x // error

class Other(val x: Int):
  override def hashCode(): Int = x // error
  // these are not the universal ones
  def equals(that: Other): Boolean = true
  def hashCode(seed: Int): Int = seed

trait Shape:
  def equals(that: Any): Boolean // error

// what the compiler writes is not source
case class Kept(x: Int)

enum Colour:
  case Red, Green
