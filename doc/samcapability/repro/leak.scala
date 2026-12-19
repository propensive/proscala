import language.experimental.captureChecking

trait Leak[C^] extends caps.SharedCapability:
  type Self
  def leak(f: () ->{C} Self): (() -> Self)

// The lambda takes its parameter for pure, and the method it implements does not.
def leakClosure[C^](f: () ->{C} Unit): (() -> Unit) =
  val l: Leak[C] { type Self = Unit } = (f: () -> Unit) => f
  l.leak(f)
