import scala.reflect.TypeTest

trait Box { type Content }

object Boxes:
  opaque type Open <: Box = Box

  given test: [S <: Box] => TypeTest[S, Open]:
    def unapply(box: S): Option[box.type & Open] = Some(box.asInstanceOf[box.type & Open])

import Boxes.*

def open(box: Box { type Content = Int }): Box { type Content = Int } & Open = box match
  case open: Open => open
