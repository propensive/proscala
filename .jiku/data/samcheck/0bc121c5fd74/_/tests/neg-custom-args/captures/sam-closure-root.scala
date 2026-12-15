//> using options -Zcheck-sam-closures
import language.experimental.captureChecking

trait Maker[self]:
  def make(value: self): () -> Int

class Cell(val count: Int)

def lambda: Maker[Cell^] = cell => () => 1 // error
