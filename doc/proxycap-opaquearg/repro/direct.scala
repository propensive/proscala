import language.experimental.captureChecking
import language.experimental.separationChecking
import lib.Table

object Escape:
  def direct(): Unit =
    var later: () => Unit = () => ()
    Table.build { table => later = () => table.put(1) }
    later()
