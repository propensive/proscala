//> using options -Zcheck-sam-closures
import language.experimental.captureChecking

trait Maker[self]:
  def make(value: self): () -> Object

class Cell(val count: Int)

// `make` promises a pure function, but the one this returns retains `cell`
def lambda[retained^]: Maker[Cell^{retained}]^{retained} = cell => () => cell // error

def explicit[retained^]: Maker[Cell^{retained}]^{retained} = new Maker[Cell^{retained}]:
  def make(cell: Cell^{retained}): () -> Object = () => cell // error

def escape(cell: Cell^): () -> Object = lambda[{cell}].make(cell)
