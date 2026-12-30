package app

import language.experimental.captureChecking

// Names a class of each source on the source path
object Use:
  def plain(x: lib.Plain): Object = x.value
  def empty(x: lib.Empty): String = x.name
  def several(x: lib.Several^): Int = 2
  def both(x: lib.Both): lib.Named = x.value
