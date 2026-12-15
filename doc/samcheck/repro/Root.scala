import language.experimental.captureChecking

trait Maker[self]:
  def make(value: self): () -> Int

class Cell(var count: Int)

def lambda: Maker[Cell^] = cell => () => cell.count
