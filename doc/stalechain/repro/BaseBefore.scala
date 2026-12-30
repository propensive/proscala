import dotty.tools.dotc.interactive.{InteractiveDriver, LogicalPackagesProvider}

// The driver, as it is constructed before upstream #26776: the provider makes the logical
// source path in a context of its own.
class Base(settings: List[String], provider: LogicalPackagesProvider)
extends InteractiveDriver(settings, Some(provider.root))
