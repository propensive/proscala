package proj

// Another source of the project, which names a class nested in the object that the file
// being edited defines.
class Helper(val item: Subject.Item):
  def size: Int = item.d1(Nil).length
  def same(other: Subject.Item): Subject.Item = other

object Other:
  def use(item: Subject.Item): Int = new Helper(item).size
