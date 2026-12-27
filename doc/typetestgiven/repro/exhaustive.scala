import scala.reflect.Typeable

object Lib:
  opaque type Text = String

  object Text:
    def apply(string: String): Text = string

    // a given with a body: an object of a class of its own, which implements `unapply`
    given typeable: Typeable[Text]:
      def unapply(value: Any): Option[value.type & Text] = value match
        case string: String => Some(string.asInstanceOf[value.type & Text])
        case _              => None

  opaque type Word = String

  object Word:
    def apply(string: String): Word = string

    // an alias given: a value of the type `Typeable[Word]`
    given typeable: Typeable[Word] = new Typeable[Word]:
      def unapply(value: Any): Option[value.type & Word] = value match
        case string: String => Some(string.asInstanceOf[value.type & Word])
        case _              => None

enum Trouble:
  case Missing, Broken

import Lib.*

def text(value: Text | Trouble): Int = value match
  case trouble: Trouble => 1
  case content: Text    => 2

def word(value: Word | Trouble): Int = value match
  case trouble: Trouble => 1
  case content: Word    => 2

@main def exhaustive(): Unit =
  println(s"${text(Text("hello"))} ${text(Trouble.Missing)} ${word(Word("hello"))} ${word(Trouble.Broken)}")
