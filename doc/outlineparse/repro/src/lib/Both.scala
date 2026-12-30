package lib

trait Named
trait Sized

// `Named with Sized`: an intersection, as Scala 2 writes it
class Both(val value: Named with Sized)
