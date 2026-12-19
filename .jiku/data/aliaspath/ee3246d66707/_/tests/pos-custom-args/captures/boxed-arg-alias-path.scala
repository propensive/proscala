import caps.*

// A capability passed for a type parameter is boxed, and the parameter was then replaced
// in the rest of the method's type by the argument's widened type, `S^{s}`, where the
// typer had put its path, `s.type`. In the alias of a type member that is another type:
// the brand `Ord { type Form = s.type }`, which the later arguments were typed with, no
// longer conformed.
class S extends Mutable:
  update def set(i: Int): Unit = ()

class Ord { type Form }

def iterate[T, C^](v: T)(f: (Ord { type Form = v.type }) ->{C} Unit): Unit = ()
def extent[T](v: T): Ord { type Form = v.type } = new Ord().asInstanceOf[Ord { type Form = v.type }]

extension (s: S^) def put(o: Ord { type Form = s.type }): Unit = s.set(1)

def test(s: S^): Unit =
  iterate(s)(o => s.put(o))
  s.put(extent(s))
