import scala.Universal

trait Comparable[-Left, -Right]:
  def same(left: Left, right: Right): Boolean

object Comparable:
  given Comparable[Int, Int] = (left, right) => Universal.equal(left, right)

extension [Left](left: Left)
  def ==[Right](right: Right)(using comparable: Comparable[Left, Right]): Boolean =
    comparable.same(left, right)

// nothing says how two arrays are compared, or an Int with a Long
def arrays(left: Array[Int], right: Array[Int]): Boolean = left == right
def mixed(left: Int, right: Long): Boolean = left == right
