// The result of `make` has a capability in an invariant position, which is a
// different capability for each instance of the type, so that no method can
// return the result of `make` as its own. An export forwarder does just that,
// and is correct by construction.
class Ref[T]

object lib:
  def make(): Ref[() => Unit] = new Ref
  inline def makeInline(): Ref[() => Unit] = new Ref

export lib.{make, makeInline}

def test(): Unit =
  val ref = make()
  val ref2 = makeInline()
