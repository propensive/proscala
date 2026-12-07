//> using options -Zbare-any -experimental

import scala.language.dynamics

class Lock

// The escape hatch reaches the hidden members
class Gate:
  private var open = false
  def await(): Unit = Universal.synchronized(this):
    while !open do Universal.wait(this)
  def await(lock: Lock): Unit = Universal.synchronized(lock):
    Universal.wait(lock, 10L)
    Universal.wait(lock, 10L, 5)
    Universal.notify(lock)
    Universal.notifyAll(lock)

// A class may call the `clone` it inherits, through `super`; the `clone` which
// a class of Java or of the standard library defines is an ordinary member
class Copy extends Cloneable:
  def duplicate(): Copy = Universal.cast[Copy](super.clone())

def copies(copy: Copy, array: Array[Int], list: java.util.ArrayList[String]) =
  (copy.duplicate(), array.clone(), list.clone())

// `toString` may be overloaded, a case class is still given one, and `equals`
// and `hashCode` may still be overridden
class Radix(value: Int):
  def toString(radix: Int): String = Integer.toString(value, radix)
  override def hashCode: Int = value

case class Pixel(x: Int, y: Int)

// The names are free: for extension methods,
extension (lock: Lock)
  def notify(message: String): String = message
  def wait(seconds: Double): Double = seconds

def extensions(lock: Lock): (String, Double) = (lock.notify("now"), lock.wait(1.5))

// for dynamic members,
class Record extends Dynamic:
  def selectDynamic(name: String): String = name

def dynamic(record: Record): String = record.notify + record.wait

// for a class's own members,
class Queue:
  def wait(seconds: Double): Double = seconds
  def patience: Double = wait(2.0)

// and for a definition further out, which the inherited member no longer shadows
def notifyAll(count: Int): Int = count

class Listener:
  def run(): Int = notifyAll(3)

// What the compiler generates is unaffected
enum Colour:
  case Red, Green

object Lazy:
  lazy val value: Int = 1

case class Point(x: Int, y: Int)

// `equals` is still defined, and an override still calls what it overrides
class Key(val id: Int):
  override def equals(that: Any): Boolean = that match
    case that: Key => id == that.id || super.equals(that)
    case _         => false

  override def hashCode: Int = id

// An overload of `equals` is the class's own member, and so are Java's static ones
class Version(val number: Int):
  def equals(that: Version): Boolean = number == that.number

def equality(key: Key, version: Version, bytes: Array[Byte], any: Any): Boolean =
  key == key && Universal.equals(key, any) && version.equals(version)
  && java.util.Arrays.equals(bytes, bytes) && java.util.Objects.equals(key, any)

// The class of a value has its static type
def classes(key: Key, any: Any): (Class[? <: Key], Class[?], Class[Key]) =
  (Universal.getClass(key), Universal.getClass(any), classOf[Key])

extension (key: Key) def getClass(prefix: String): String = prefix
def named(key: Key): String = key.getClass("key")

// The text, the identity and the monitor of a value are reached explicitly,
// and Java's static methods of the same names are ordinary methods
def texts(key: Key, any: Any, number: Int, builder: java.lang.StringBuilder): List[String] =
  List(Universal.toString(key), Universal.toString(any), Universal.toString(number),
      Universal.toString(builder), Integer.toString(number), java.util.Objects.toString(any),
      String.valueOf(any))

def identity(key: Key, other: Key | Null): Boolean =
  Universal.eq(key, other) && !Universal.eq(key, null)

def guarded(key: Key): Int = Universal.synchronized(key)(key.id)

extension (key: Key)
  infix def eq(that: Key): Boolean = key.id == that.id
  def synchronized(text: String): String = text

def freed(key: Key): Boolean = (key eq key) && key.synchronized("") == ""

// A cast is written explicitly; a type test and a pattern are unaffected, and
// so are the casts the compiler writes for them
def narrowed(any: Any, keys: List[Any]): (Key, List[Key], Boolean, Int) =
  val id = any match
    case key: Key => key.id
    case _        => 0

  (Universal.cast[Key](any), Universal.cast[List[Key]](keys), any.isInstanceOf[Key], id)

extension (key: Key) def asInstanceOf(text: String): String = text
def recast(key: Key): String = key.asInstanceOf("key")
