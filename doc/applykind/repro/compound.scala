class Held
class Mark:
  type Form

class Cursor:
  inline def hold[result](inline action: Held ?=> result): result = action(using new Held)
  def mark(using held: Held): Mark { type Form = held.type } = new Mark { type Form = held.type }
  def grab(using held: Held)(start: Mark { type Form = held.type }): Int = 1

def compound(cursor: Cursor): Int =
  var total = 0
  cursor.hold:
    val start = cursor.mark
    total += cursor.grab(start)
  total
