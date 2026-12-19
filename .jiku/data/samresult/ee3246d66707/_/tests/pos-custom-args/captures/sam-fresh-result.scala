import caps.*

// A lambda for a SAM type whose method gives a fresh capability, `Stream^`. Its body
// captures two: what the iterator it is given hides, and the stream's own. Both flow
// into the one of the result, as they do in the class which the lambda stands for, and
// in a lambda of a function type.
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

class Cell(val count: Int)
class Box(val cell: Cell^)

trait Wrapper:
  def wrap(consume value: Cell^): Box^

// A fresh result may hide a parameter which is consumed, as in a class
def wrapper: Wrapper = cell => Box(cell)
