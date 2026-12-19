import language.experimental.captureChecking

// The instance found for a pattern of `summonFrom` with a wildcard is cast to a type
// which holds an approximation of its own: the alias `Result = Data` must keep the
// empty capture set of `Data` there.
class Buf extends caps.Mutable

object Frozen:
  type Data = Buf^{}
import Frozen.Data

trait Det:
  type Self
  type Limit
  type Result
  def get: Result

infix type under[d <: Det, l] = d { type Limit = l }
infix type to[d <: Det, r] = d { type Result = r }

class Box[r](val value: r)
inline def box[r](v: r): Box[r] = Box[r](v)

transparent inline def find[label]: Any =
  scala.compiletime.summonFrom:
    case det: (Det { type Self = label } under (? <: Int)) => box[det.Result](det.get)

given gif: (Det { type Self = String } under Int to Data) = ???

def test(): Data =
  val b = find[String]
  b.value
