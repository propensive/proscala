import scala.Universal

// the compiler still gives a case class its `equals` and `hashCode`
case class Pair(left: Int, right: String)

@main def Hashing(): Unit =
  val set = new java.util.HashSet[Pair]
  set.add(Pair(1, "one"))
  val same = Universal.hashCode(Pair(1, "one")) - Universal.hashCode(Pair(1, "one"))
  println(s"${set.contains(Pair(1, "one"))} $same ${Universal.hash(1.0) - Universal.hash(1)}")
