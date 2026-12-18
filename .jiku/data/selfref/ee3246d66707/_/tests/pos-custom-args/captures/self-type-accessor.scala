// A parameterless method whose result type is `this.type` returns that
// reference: a member selected from the call is selected from the path.
trait D:
  type Self
  type Form
  inline def me: this.type = this
  def me2: this.type = this
  def dec(v: Form): Self
  def a(v: Form): Self = me.dec(v)
  def b(v: Form): Self = me2.dec(v)

trait E extends caps.SharedCapability:
  type Self
  type Form
  inline def me: this.type = this
  def me2: this.type = this
  def dec(v: Form): Self
  def a(v: Form): Self = me.dec(v)
  def b(v: Form): Self = me2.dec(v)
