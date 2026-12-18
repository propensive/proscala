import language.experimental.captureChecking

// A stable identifier's pattern is, under `-Zbare-patterns`, the closure which compares it
// with the scrutinee. The capture checker, which rechecks patterns, meets it as a pattern
// whose function is the closure's `apply`, and no extractor.

class Cap extends caps.SharedCapability:
  def go(): Unit = ()

object Colours:
  val red: String = "red"
  val green: String = "green"

def name(colour: String): Int = colour match
  case Colours.red => 1
  case Colours.green => 2
  case _ => 0

def effect(colour: String)(using cap: Cap^): Unit = colour match
  case Colours.red => cap.go()
  case _ => ()
