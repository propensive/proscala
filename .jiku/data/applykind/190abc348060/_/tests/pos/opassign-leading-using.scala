// An untyped application is typed more than once when the first attempt
// fails: `total += e` is tried as a method `+=`, with an implicit conversion
// of `total`, and then as `total = total + e`, each of which types `e`. Typing
// `cursor.grab(start)` gives its function part a type in place, and that type
// is a method with a leading using clause; it must not make the application
// one which passes `start` to that clause.

class Held
class Mark:
  type Form

class Cursor:
  inline def hold[result](inline action: Held ?=> result): result = action(using new Held)
  def mark(using held: Held): Mark { type Form = held.type } = new Mark { type Form = held.type }
  def grab(using held: Held)(start: Mark { type Form = held.type }): Int = 1
  def size(using held: Held)(scale: Int): Int = scale

def compound(cursor: Cursor): Int =
  var total = 0
  cursor.hold:
    val start = cursor.mark
    total += cursor.grab(start)
  total

def plain(cursor: Cursor)(using Held): Int =
  var total = 0
  total += cursor.size(2)
  total -= cursor.size(1)
  total
