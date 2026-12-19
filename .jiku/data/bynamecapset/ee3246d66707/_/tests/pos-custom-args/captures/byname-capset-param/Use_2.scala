import caps.*

// The by-name parameter's capture set is the method's capture set parameter. Read from
// TASTy it stayed an annotation on the result type, in which the parameter was not
// replaced by the variable of the call, and the argument had to be pure.
class Ref extends Mutable:
  update def set(): Unit = ()

def test(ref: Ref^): Unit =
  lib.either(ref.set())(_ => ref.set())
  lib.inlined(ref.set())(_ => ref.set())
