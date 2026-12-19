import language.experimental.captureChecking

// The parameters of a lambda for a refined capability class are still compared
// with those of the method it implements.
trait Leak[C^] extends caps.SharedCapability:
  type Self
  def leak(f: () ->{C} Self): (() -> Self)

def leakClosure[C^](f: () ->{C} Unit): (() -> Unit) =
  val l: Leak[C] { type Self = Unit } = (f: () -> Unit) => f  // error
  l.leak(f)
