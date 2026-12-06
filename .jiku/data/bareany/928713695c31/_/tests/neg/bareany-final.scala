//> using options -Zbare-any -experimental

class Named(name: String):
  override def toString: String = name // error

class Twin extends Cloneable:
  override def clone(): Twin = this // error
  override def finalize(): Unit = () // error

trait Described:
  def toString: String // error

enum Colour:
  case Red, Green
  override def toString: String = "colour" // error

object Singleton:
  override def toString(): String = "singleton" // error
