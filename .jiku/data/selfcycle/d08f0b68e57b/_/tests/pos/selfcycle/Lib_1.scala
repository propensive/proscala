package lib

// Not capture checked. `Run` is among the base classes of the self type of its own
// parent, as `dotty.tools.dotc.Run` is, of `ImplicitRunInfo` and `ConstraintRunInfo`.
trait Info:
  self: Run =>

class Run extends Info

class Driver:
  val run: Run | Null = null

// The same, where the class is an argument of the self type
class Holder[T]

trait Held:
  self: Holder[Kept] =>

class Kept extends Holder[Kept], Held

class Keeper:
  val kept: Kept | Null = null
