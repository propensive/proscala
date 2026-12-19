//> using options -Werror -Yexplicit-nulls

// `.nn` is transparent and inline: its expansion is cast to `x.type & T`, where `T` is
// inferred as `Packet | Termination$`. The intersection used to lose `Termination$`,
// because the atoms of `x.type` and of the object share no name, so the first case
// was reported unreachable and removed, and the cast was to `Packet`.

class Packet(val size: Int)
object Termination

class Member:
  def next: Packet | Termination.type | Null = Termination

  def receive(): Int = next.nn match
    case Termination    => -1
    case packet: Packet => packet.size
