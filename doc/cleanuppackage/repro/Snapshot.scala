package lib

inline trait Snapshot[operand]:
  protected var held: Int = 0
  def adopt(value: operand): Unit = held += 1
