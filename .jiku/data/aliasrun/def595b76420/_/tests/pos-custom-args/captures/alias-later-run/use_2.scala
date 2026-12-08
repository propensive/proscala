package app

object Use:
  val one: Int = Macro.one()
  case class Counted(name: String, count: lib.Optional[Int])
  def second(count: lib.Optional[Int]): lib.Optional[Int] = lib.keep(count)
