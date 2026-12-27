import language.experimental.captureChecking
import language.experimental.separationChecking
import caps.*

def use(ref: Ref^): Unit =
  val view: View^{ref.rd} = View(ref)
  println(view.width)
