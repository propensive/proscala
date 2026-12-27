import language.experimental.captureChecking
import language.experimental.separationChecking
import caps.*

// Checked after A.scala: the result of `View(ref)` is `View^{ref.rd}`, of this `ref`.
def use(ref: Ref^): Unit =
  val view: View^{ref.rd} = View(ref)
  println(view.width)
