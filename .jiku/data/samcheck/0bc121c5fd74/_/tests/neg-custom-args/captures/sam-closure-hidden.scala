//> using options -Zcheck-sam-closures
import language.experimental.captureChecking
import language.experimental.separationChecking

class Cell(val count: Int)
class Box(val cell: Cell^)

trait Wrapper:
  def wrap(value: Cell^): Box^

// `wrap` promises a fresh result, but this one hides its parameter
def lambda: Wrapper = cell => Box(cell) // error
