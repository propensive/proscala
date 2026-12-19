import language.experimental.captureChecking
import caps.*

class Ref extends Mutable:
  update def set(): Unit = ()

def test(ref: Ref^): Unit =
  lib.either(ref.set())(_ => ref.set())
  lib.inlined(ref.set())(_ => ref.set())
