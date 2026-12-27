import language.experimental.captureChecking
import language.experimental.separationChecking
import caps.*

class Ref extends Stateful:
  private var value = 0
  def get: Int = value
  update def set(next: Int): Unit = value = next

class View(read: () ->{any.rd} Int):
  def width: Int = read()

object View:
  // The result reads `ref`, and names it by a read-only capability of the parameter.
  def apply(ref: Ref^{any.rd}): View^{ref.rd} = new View(() => ref.get)

  // An overload: the override check at the end of this file's capture checking looks
  // `apply` up by signature, which asks whether each alternative's result depends on
  // its parameters, with capture sets ignored.
  def apply(width: Int): View = new View(() => width)

class Form(view: View^) extends ExclusiveCapability, Stateful:
  update def fill(source: Ref^): Unit = source.set(view.width)

object Form:
  def apply(view: View^): Form^{view, any} = new Form(view)
