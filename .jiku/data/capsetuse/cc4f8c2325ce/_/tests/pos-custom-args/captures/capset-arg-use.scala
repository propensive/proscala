import caps.*

// A capability named in a capture set argument is an access through its definition, as
// a reference to it in a term is. It was reported as an access to what the definition
// hides, since the access is charged to the type application and not to a tree whose
// root is the capability.
class Ref extends Mutable:
  private var value = 0
  def get: Int = value
  update def set(next: Int): Unit = value = next

def read[C^](ref: Ref^{C}): Int = ref.get
def either[C^](first: () ->{C} Unit, second: () ->{C} Unit): Unit = first()

def test(): Int =
  val ref = Ref()
  val a = read(ref)
  ref.set(a)
  either(() => ref.set(1), () => ref.set(2))
  read[{ref}](ref)
