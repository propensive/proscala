import language.experimental.captureChecking

// A typeclass whose instances are capabilities, with the type it is for as a member.
trait Sink extends caps.SharedCapability:
  type Self
  def log(level: Int, event: => Self): Unit

@main def run(): Unit =
  val events = collection.mutable.ListBuffer[String]()

  // a lambda for the refined single-abstract-method type
  val sink: Sink { type Self = String } = (_, event) => events += event

  sink.log(1, "started")
  println(events.mkString)
