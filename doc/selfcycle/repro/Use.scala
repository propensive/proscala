import language.experimental.captureChecking

// Nothing here names `Run`: capture checking is the first to ask for its base classes,
// for what the field of a new `Driver` captures.
object Use:
  def driver: lib.Driver = new lib.Driver
