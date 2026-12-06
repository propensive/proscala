class Named(name: String):
  override def toString: String = name

class Twin extends Cloneable:
  override def clone(): Twin = this
