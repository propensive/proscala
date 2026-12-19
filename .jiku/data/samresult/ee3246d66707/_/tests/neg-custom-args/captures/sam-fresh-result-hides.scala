import language.experimental.captureChecking
import language.experimental.separationChecking

class Cell(val count: Int)
class Box(val cell: Cell^)

trait Wrapper:
  def wrap(value: Cell^): Box^

trait Maker:
  def make(value: Int): Box^

// The method promises a fresh result, as it would in a class which implements it:
// one which hides a parameter, or a capability of an enclosing method, is not fresh.
def hidesParameter: Wrapper = cell => Box(cell) // error

def hidesOuter(outer: Cell^): Maker^{outer} = n => Box(outer) // error
