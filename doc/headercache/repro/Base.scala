package dotty.tools.dotc

import dotty.tools.dotc.interactive.{CachedLogicalPackage, InteractiveDriver}

// The driver, as it is constructed from upstream #26776 on.
abstract class Base(settings: List[String]) extends InteractiveDriver(settings, CachedLogicalPackage.none)
