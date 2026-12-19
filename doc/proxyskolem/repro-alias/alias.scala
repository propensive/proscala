import language.experimental.captureChecking
import language.experimental.separationChecking
type Data = Array[Byte]^{}
class M[k, v]
object M:
  def swift[k, v](m: M[k, v], key: k): v | Null = null
trait App[S]:
  type Operand
  type Result
object App:
  given map: [k, e] => App[M[k, e]]:
    type Operand = k
    type Result = e
extension [v](inline o: v | Null) inline def or(inline d: => v): v = if o == null then d else o.asInstanceOf[v]
extension [S](value: S)(using app: App[S])
  transparent inline def at[i](k: i)(using i <:< app.Operand): app.Result | Null =
    val key: app.Operand = k.asInstanceOf[app.Operand]
    M.swift[app.Operand, app.Result](value.asInstanceOf[M[app.Operand, app.Result]], key)
def test(hs: M[String, Data]): Data =
  hs.at("").or(???)
