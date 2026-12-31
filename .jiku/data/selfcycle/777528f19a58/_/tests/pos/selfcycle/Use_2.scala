import language.experimental.captureChecking

// Nothing here names `Run` or `Kept`, so capture checking is the first to ask for the
// base classes of each: for what a field of the new instance captures.
object Use:
  def driver: lib.Driver = new lib.Driver
  def keeper: lib.Keeper = new lib.Keeper
