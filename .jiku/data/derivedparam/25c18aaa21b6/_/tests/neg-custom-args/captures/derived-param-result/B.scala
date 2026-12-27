import language.experimental.captureChecking
import language.experimental.separationChecking
import caps.*

// Checked after A.scala: the form's view reads `ref`, which the argument hides.
def conduct(ref: Ref^): Unit =
  val view = View(ref)
  Form(view).fill(ref) // error
