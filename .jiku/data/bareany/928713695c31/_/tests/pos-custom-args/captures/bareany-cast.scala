//> using options -Zbare-any -experimental

class Iter[T] extends caps.ExclusiveCapability

trait Source:
  type Operand
  def iterate(count: Int): Iter[Operand]^

// The value which is cast is the receiver of the cast, and not an argument to
// a method: a fresh capability may be cast, which could not be passed
def neutral(source: Source): AnyRef = Universal.cast[AnyRef](source.iterate(1))

// The type which is written is the type of the cast, capture set and all
def restored(value: AnyRef, source: Source): Iter[source.Operand]^ =
  Universal.cast[Iter[source.Operand]^](value)

def pure(function: () => Int): () -> Int = Universal.cast[() -> Int](function)
