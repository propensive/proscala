import language.experimental.captureChecking

class Ref[T]

object lib:
  def make(): Ref[() => Unit] = new Ref
  inline def makeInline(): Ref[() => Unit] = new Ref

export lib.{make, makeInline}
