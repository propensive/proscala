//> using options -Werror

// A type pattern which is tested by a `TypeTest` covers the type it tests for, whether the
// instance is an alias for a value or, as a given with a body is, of a class of its own.

import scala.reflect.Typeable

object Lib:
  opaque type Text = String
  object Text:
    given typeable: Typeable[Text]:
      def unapply(value: Any): Option[value.type & Text] = value match
        case string: String => Some(string.asInstanceOf[value.type & Text])
        case _              => None

  opaque type Word = String
  object Word:
    given typeable: Typeable[Word] = new Typeable[Word]:
      def unapply(value: Any): Option[value.type & Word] = value match
        case string: String => Some(string.asInstanceOf[value.type & Word])
        case _              => None

  opaque type Many[T] = List[T]
  object Many:
    given typeable: [T] => Typeable[Many[T]]:
      def unapply(value: Any): Option[value.type & Many[T]] = value match
        case list: List[?] => Some(list.asInstanceOf[value.type & Many[T]])
        case _             => None

enum Trouble:
  case Missing, Broken

import Lib.*

def text(value: Text | Trouble): Int = value match
  case trouble: Trouble => 1
  case content: Text    => 2

def word(value: Word | Trouble): Int = value match
  case trouble: Trouble => 1
  case content: Word    => 2

def nested(value: Option[Text | Trouble]): Int = value match
  case Some(trouble: Trouble) => 1
  case Some(content: Text)    => 2
  case None                   => 3

def many(value: Many[Int] | Trouble): Int = value match
  case trouble: Trouble   => 1
  case content: Many[Int] => 2
