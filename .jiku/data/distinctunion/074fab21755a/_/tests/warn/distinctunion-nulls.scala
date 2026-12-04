//> using options -Yexplicit-nulls

object Opaques:
  opaque type Unset = Null
  val Unset: Unset = null
import Opaques.*

type Optional[value] = Unset | value

object Nulls:
  def unbounded[T](x: T | Null): Unit = () // warn
  def optional[T](x: Optional[T]): Unit = () // warn
  def any(x: Optional[Any]): Unit = ()
  def reference[T <: AnyRef](x: T | Null, y: Optional[T]): Unit = ()
  def concrete(x: String | Null, y: Optional[String]): Unit = ()
