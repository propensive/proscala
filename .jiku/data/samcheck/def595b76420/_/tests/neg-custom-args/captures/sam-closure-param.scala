//> using options -Zcheck-sam-closures
import language.experimental.captureChecking

trait Keeper[self]:
  def keep(value: self): Cell

class Cell(val count: Int)

// `keep` takes a cell which retains something, and this gives it out as a pure one
def lambda[retained^]: Keeper[Cell^{retained}]^{retained} = (cell: Cell) => cell // error
