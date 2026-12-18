// A type argument which is inferred, for a type parameter bounded by `AnyKind`,
// gets a capture set variable like any other: `AnyKind`'s empty capture set
// does not make the argument pure. `quoted.Type.of[T <: AnyKind]` is found by
// an implicit search for a `Type[Cap]`, whose `Cap` captures.
import scala.quoted.*

trait Cap extends caps.Control

class Inv[T <: AnyKind]
object Inv:
  given inv: [T <: AnyKind] => Inv[T] = new Inv[T]

def need[T](using Inv[T]): Unit = ()
def summonIt[T: Type](using Quotes): Option[Expr[T]] = Expr.summon[T]

def test(using Quotes): Unit =
  need[Cap]
  val x = summonIt[Cap]
  ()
