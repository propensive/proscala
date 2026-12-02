package demo

object Use:
  val names: String = Macro.names[(Alpha, Epsilon, Beta, Zeta, Gamma, Eta, Delta, Theta)]

  @main def show(): Unit = println(names)
