// A type test which is an instance of a class of its own covers no more than the type it
// tests for, and is the same test wherever it is used.

import scala.reflect.Typeable

object Lib:
  opaque type Text = String
  object Text:
    given typeable: Typeable[Text]:
      def unapply(value: Any): Option[value.type & Text] = value match
        case string: String => Some(string.asInstanceOf[value.type & Text])
        case _              => None

enum Trouble:
  case Missing, Broken

import Lib.*

def partial(value: Text | Trouble | Int): Int = value match // warn
  case trouble: Trouble => 1
  case content: Text    => 2

def twice(value: Any): Int = value match
  case content: Text => 1
  case content: Text => 2 // warn
  case _             => 3
