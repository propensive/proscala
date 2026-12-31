package lib

// Compiled without capture checking. `Run` is a base class of the self type of its own
// parent, as `dotty.tools.dotc.Run` is, of `ImplicitRunInfo` and `ConstraintRunInfo`.
trait Info:
  self: Run =>

class Run extends Info

class Driver:
  val run: Run | Null = null
