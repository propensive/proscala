package dotty.tools
package dotc
package transform

import core.*
import Contexts.*, Symbols.*, Decorators.*
import MegaPhase.*

/** Put back the closures which `ExpandSAMs` expanded to anonymous classes only
 *  so that capture checking checks them as classes.
 *
 *  A closure implementing a trait which the platform can implement with a lambda
 *  stays a `Closure` node through `ExpandSAMs`, and capture checking checks such
 *  a node less than it checks the anonymous class which the closure stands for,
 *  and which the same source is on a platform that cannot keep it: the method is
 *  never compared with the one it implements. Under `-Zcheck-sam-closures`,
 *  `ExpandSAMs` expands these closures too, in a compilation unit which is
 *  capture checked, and marks them. This phase, which runs straight after capture
 *  checking, turns
 *
 *      { def $anonfun(...) = ...; { final class $anon() extends T { ... }; new $anon() } }
 *
 *  back into
 *
 *      { def $anonfun(...) = ...; closure($anonfun: T) }
 *
 *  so that what is emitted for them does not change.
 */
class RestoreSAMs extends MiniPhase:
  import ast.tpd.*

  override def phaseName: String = RestoreSAMs.name

  override def description: String = RestoreSAMs.description

  override def isEnabled(using Context): Boolean =
    config.Proscala.enabled(config.Proscala.SamClosures) && !ctx.settings.scalajs.value

  override def transformBlock(tree: Block)(using Context): Tree =
    tree.getAttachment(ExpandSAMs.CheckedAsClass) match
      case Some((fn, tpe)) =>
        tree.stats.filter(_.symbol == fn) match
          case stats @ (_ :: Nil) =>
            tree.removeAttachment(ExpandSAMs.CheckedAsClass)
            cpy.Block(tree)(stats,
              Closure(Nil, ref(fn), TypeTree(tpe)).withSpan(tree.expr.span))
          case _ => tree // not the block it was: the class stands
      case None => tree

object RestoreSAMs:
  val name: String = "restoreSAMs"
  val description: String = "put back the closures expanded to be capture checked as classes"
