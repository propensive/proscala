//> using options -experimental
import scala.language.experimental.inlineTraits
import scala.language.experimental.specializedTraits
import scala.specialize.Specialized

abstract class Base[A]:
  def first: A
  def twice: (A, A) = (first, first)

abstract class Named(val name: String):
  def label: String = s"<$name>"

trait Marker

inline trait Holder[A: Specialized](value: A) extends Base[A]:
  def first: A = value

inline trait Tagged[A: Specialized](value: A) extends Named, Marker:
  def get: A = value

inline trait Deeper[A: Specialized](value: A) extends Holder[A]:
  def second: A = value

final class IntHolder extends Holder[Int](1)
final class TaggedInt extends Named("int"), Tagged[Int](7)
final class DeepLong extends Deeper[Long](5L), Holder[Long](6L)

@main def Test =
  val h: Holder[Int] = IntHolder()
  val b: Base[Int] = h
  println(s"${h.first} ${b.first} ${b.twice}")
  val t = TaggedInt()
  println(s"${t.get} ${t.label} ${(t: Named).name} ${t.isInstanceOf[Marker]}")
  val d = DeepLong()
  println(s"${d.first} ${d.second} ${(d: Base[Long]).twice}")
  val a = new Holder[Double](2.5) {}
  println(s"${a.first} ${(a: Base[Double]).twice}")
  println(classOf[IntHolder].getMethod("first").getReturnType)
