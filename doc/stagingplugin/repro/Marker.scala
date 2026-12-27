import dotty.tools.dotc.ast.tpd
import dotty.tools.dotc.core.Contexts.Context
import dotty.tools.dotc.plugins.{PluginPhase, StandardPlugin}

// A plugin of one phase, placed as most are: after the frontend and before pickling.
class Marker extends StandardPlugin:
  val name = "marker"
  val description = "says which methods it is given"

  override def initialize(options: List[String])(using Context): List[PluginPhase] =
    List(MarkerPhase())

class MarkerPhase extends PluginPhase:
  val phaseName = "marker"
  override val runsAfter = Set("posttyper")
  override val runsBefore = Set("pickler")

  override def transformDefDef(tree: tpd.DefDef)(using Context): tpd.Tree =
    println(s"marker: ${tree.symbol.name}")
    tree
