import language.experimental.captureChecking
import language.experimental.separationChecking
import lib.Table

object Escape:
  def viaInline(): Unit =
    var later: () => Unit = () => ()
    Table.viaInline { table => later = () => table.put(1) }
    later()
