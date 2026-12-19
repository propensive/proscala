class Packet(val size: Int)
object Termination

class Member:
  def next: Packet | Termination.type | Null = Termination

  def receive(): Int = next.nn match
    case Termination    => -1
    case packet: Packet => packet.size

@main def run(): Unit = println(s"received ${Member().receive()}")
