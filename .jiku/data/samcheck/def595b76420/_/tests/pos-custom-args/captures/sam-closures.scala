//> using options -Zcheck-sam-closures
import language.experimental.captureChecking

class Cell(val count: Int)

trait Maker[self]:
  def make(value: self): () -> Int

trait Shown:
  type Self
  def show(value: Self): String

trait Summed:
  def sum(values: Int*): Int

def pure: Maker[Cell] = cell =>
  val count = cell.count
  () => count

def shown: Shown { type Self = Cell } = cell => cell.count.toString

def summed: Summed = values => values.sum

def capturing(cell: Cell^): Maker[Int]^{cell} = n => { val m = cell.count + n; () => m }

def runnable(cell: Cell^): Runnable^{cell} = () => println(cell.count)

def comparator: java.util.Comparator[Cell] = (left, right) => left.count - right.count

@main def run(): Unit =
  val cell = Cell(1)
  runnable(cell).run()
  println(pure.make(cell)() + summed.sum(1, 2) + capturing(cell).make(1)())
  println(shown.show(cell))
