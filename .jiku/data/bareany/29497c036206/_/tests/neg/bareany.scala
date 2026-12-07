//> using options -Zbare-any -experimental

class Lock

class Gate:
  def await(): Unit = Universal.synchronized(this):
    wait() // error
    wait(10L) // error
    this.wait() // error
    notify() // error
    notifyAll() // error

class Copy extends Cloneable:
  def copy(): AnyRef = clone() // error
  def close(): Unit = finalize() // error

def test(lock: Lock, text: String, any: AnyRef) =
  lock.wait() // error
  lock.wait(10L) // error
  lock.wait(10L, 5) // error
  lock.notify() // error
  lock.notifyAll() // error
  text.wait() // error
  any.notify() // error
  val f: () => Unit = lock.notifyAll // error
  import lock.notify as wake
  wake() // error

case class Pair(left: Int, right: Int):
  def same(that: Pair): Boolean = equals(that) // error
  def kind: Class[?] = getClass // error

class Key(val id: Int):
  override def equals(that: Any): Boolean = that match
    case that: Key => id == that.id
    case _         => false

  override def hashCode: Int = id

def equality(pair: Pair, key: Key, text: String, any: Any) =
  pair.equals(pair) // error
  key.equals(key) // error
  text.equals("") // error
  any.equals(text) // error
  1.equals(2) // error
  any.getClass // error
  text.getClass.getName // error

case class Label(name: String):
  def text: String = toString // error
  def locked: String = synchronized(name) // error

def universal(label: Label, text: String, any: Any, builder: java.lang.StringBuilder) =
  label.toString // error
  text.toString // error
  any.toString // error
  1.toString // error
  builder.toString() // error
  label eq label // error
  text ne text // error
  label.synchronized(text) // error

class Shape:
  def circle: Circle = asInstanceOf[Circle] // error

class Circle extends Shape

def casts(shape: Shape, any: Any, number: Int) =
  shape.asInstanceOf[Circle] // error
  any.asInstanceOf[String] // error
  number.asInstanceOf[Long] // error
  val f: Any => String = _.asInstanceOf[String] // error
