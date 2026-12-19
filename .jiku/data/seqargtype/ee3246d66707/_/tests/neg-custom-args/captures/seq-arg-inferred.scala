import language.experimental.captureChecking

// A sequence argument whose elements are not frozen is still no argument for
// frozen ones.
class Buf extends caps.Mutable

def mk[element, list <: List[element]](l: list): Seq[element] = l
def join(parts: (Buf^{})*): Unit = ()

def test(frames: List[Buf^], more: Seq[Buf^]): Unit =
  val s = mk(frames)
  join(s*) // error
  join(more*) // error
