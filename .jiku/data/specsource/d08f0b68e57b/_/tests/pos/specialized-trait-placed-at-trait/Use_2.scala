//> using options -experimental

// The specializations generated here, for traits read from TASTy, are placed in the file
// of the trait and not in this one. Checking the trees after each phase checks that
// every tree of them is in the file it claims, and that their TASTy can be read back.

import scala.collection.mutable

object Use:
  val buffer = mutable.Buffer(1)
  val cell: Any = new Cell[Char, Float]('a', 3) {}
  val defined = Outer.defines[Long, Float](Outer.table, 1L)
