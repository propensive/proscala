import language.experimental.captureChecking
import language.experimental.separationChecking
import caps.*

trait Monitor extends SharedCapability

class Iter extends Mutable:
  update def next(): Int = 1

trait Stream extends ExclusiveCapability:
  def read(): Int

object Stream:
  def apply(iterator: Iter^): Stream^{iterator, caps.any} =
    new Stream:
      def read(): Int = iterator.next()

trait Streamable[T]:
  def stream(value: T): Stream^

def emit(s: String)(using monitor: Monitor): Iter^ = Iter()

def streamable(using monitor: Monitor): Streamable[String]^{monitor} =
  json => Stream(emit(json))

def streamable2(using monitor: Monitor): Streamable[String]^{monitor} =
  json =>
    val iterator: Iter^ = emit(json)
    Stream(iterator)

def asClass(using monitor: Monitor): Streamable[String]^{monitor} =
  new Streamable[String]:
    def stream(json: String): Stream^ = Stream(emit(json))

def asFunction(using monitor: Monitor): (String => Stream^) =
  json => Stream(emit(json))
