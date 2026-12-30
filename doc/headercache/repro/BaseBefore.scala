package dotty.tools.dotc

import dotty.tools.dotc.interactive.InteractiveDriver

// The driver, as it is constructed before upstream #26776.
abstract class Base(settings: List[String]) extends InteractiveDriver(settings)
