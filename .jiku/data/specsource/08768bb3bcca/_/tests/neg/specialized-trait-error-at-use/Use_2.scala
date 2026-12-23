//> using options -experimental

// The classes generated for `Clash[Char]` are placed in the file of `Clash`, where their
// two methods `f` clash. The error is reported here, at the use which asked for them.

object Use:
  val ok: Any = new Clash[Int] {}

  val clash: Any = new Clash[Char] {} // error
