import language.experimental.captureChecking
import language.experimental.separationChecking
import caps.*

class S extends Mutable:
  update def set(i: Int): Unit = ()

class Ord { type Form }

def iterate[T, C^](v: T)(f: (Ord { type Form = v.type }) ->{C} Unit): Unit = ()
def extent[T](v: T): Ord { type Form = v.type } = new Ord().asInstanceOf[Ord { type Form = v.type }]

extension (s: S^) def put(o: Ord { type Form = s.type }): Unit = s.set(1)

def test(s: S^): Unit =
  iterate(s)(o => s.put(o))
  s.put(extent(s))
