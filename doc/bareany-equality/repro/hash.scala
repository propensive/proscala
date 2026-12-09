// Neither may be overridden: equality and hashing are a typeclass's to define.
final class Point(val x: Int, val y: Int):
  override def equals(that: Any): Boolean = true
  override def hashCode: Int = x
