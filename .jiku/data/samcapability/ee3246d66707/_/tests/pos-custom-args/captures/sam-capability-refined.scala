import language.experimental.captureChecking

// A lambda for a single-abstract-method type which is a capability class with a
// refinement: the method it implements is the one seen from the refined type.
trait Sink extends caps.SharedCapability:
  type Self
  def log(level: Int, event: => Self): Unit

trait Plain extends caps.SharedCapability:
  type Self
  def put(value: Self): Unit

trait Thunked extends caps.SharedCapability:
  type Self
  def put(value: () => Self): Unit

def test(buffer: collection.mutable.ListBuffer[String]): Unit =
  val sink: Sink { type Self = String } = (_, event) => buffer += event
  val plain: Plain { type Self = String } = value => buffer += value
  val thunked: Thunked { type Self = String } = value => buffer += value()
  sink.log(1, "one")
  plain.put("two")
  thunked.put(() => "three")
