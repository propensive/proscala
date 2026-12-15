//> using options -Zcheck-sam-closures
import language.experimental.captureChecking

trait Maker[self]:
  def make(value: self): () -> Int

class Cell(val count: Int)

// An instance retains the capture parameter its member's signature names
def lambda[retained^]: Maker[Cell^{retained}] = cell => () => 1 // error

def explicit[retained^]: Maker[Cell^{retained}] = new Maker[Cell^{retained}]: // error
  def make(cell: Cell^{retained}): () -> Int = () => 1
