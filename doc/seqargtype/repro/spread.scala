import language.experimental.captureChecking

// A mutable buffer, and the type of one which can no longer be written to.
class Buf extends caps.Mutable

object Frozen:
  type Data = Buf^{}
import Frozen.Data

// The element type is inferred from the type of the list.
def view[element, list <: List[element]](list: list): Seq[element] = list

def join(parts: Data*): Int = parts.length

def count(frames: List[Data]): Int =
  val parts = view(frames)
  join(parts*)

@main def run(): Unit = println(s"joined ${count(Nil)}")
