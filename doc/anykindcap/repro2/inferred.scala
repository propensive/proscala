import language.experimental.captureChecking

trait Cap extends caps.Control

class Inv[T <: AnyKind]
object Inv:
  given inv: [T <: AnyKind] => Inv[T] = new Inv[T]

def need[T](using Inv[T]): Unit = ()

def test: Unit =
  val t = need[Cap]
