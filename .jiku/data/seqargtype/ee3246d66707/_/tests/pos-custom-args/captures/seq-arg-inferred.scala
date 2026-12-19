import language.experimental.captureChecking

// The type tree of a sequence argument `xs*` is made by Typer from the type of `xs`:
// it is inferred, and a capability class in it has the capture set of `xs`'s elements,
// not the one its class implies.
class Buf extends caps.Mutable

object Frozen:
  type Data = Buf^{}
import Frozen.Data

def mk[element, list <: List[element]](l: list): Seq[element] = l
def join(parts: Data*): Unit = ()

def test(frames: List[Data], more: Seq[Data]): Unit =
  val s = mk(frames)
  join(s*)
  join(mk(frames)*)
  join(more*)
