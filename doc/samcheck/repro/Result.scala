import language.experimental.captureChecking

trait Maker[self]:
  def make(value: self): () -> Int

class Cell(var count: Int)

// `make` promises a pure function, but the one this returns retains `cell`
def lambda[retained^]: Maker[Cell^{retained}] = cell => () => cell.count

// so a capability escapes as a pure function
def escape(cell: Cell^): () -> Int = lambda[{cell}].make(cell)
