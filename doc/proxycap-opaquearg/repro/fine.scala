import language.experimental.captureChecking
import language.experimental.separationChecking
import lib.Table

object Fine:
  def plain(): Table = Table.viaInline { table => table.put(1) }

  def capturing(): Int =
    var count = 0
    Table.viaInline { table => table.put(1); count += 1 }
    count

  def named(): Table =
    val fill: Table.Builder^ => Unit = table => table.put(2)
    Table.viaInline(fill)

  def method(table: Table.Builder^): Unit = table.put(3)
  def eta(): Table = Table.viaInline(method)
