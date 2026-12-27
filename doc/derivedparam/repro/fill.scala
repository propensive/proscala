import language.experimental.captureChecking
import language.experimental.separationChecking
import caps.*

def conduct(ref: Ref^): Unit =
  val view = View(ref)
  // the form reads `ref` through its view, and `fill` is given `ref` to write to
  Form(view).fill(ref)
