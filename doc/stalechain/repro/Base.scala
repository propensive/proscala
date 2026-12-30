import dotty.tools.dotc.interactive.{CachedLogicalPackage, InteractiveDriver, LogicalPackagesProvider}

// The driver, as it is constructed from upstream #26776 on: its other sources are found on
// a logical source path, which the provider makes when the driver's context asks for it.
class Base(settings: List[String], provider: LogicalPackagesProvider)
extends InteractiveDriver(settings, CachedLogicalPackage(ctx ?=> Some(provider.root)))
