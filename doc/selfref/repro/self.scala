import language.experimental.captureChecking

trait D:
  type Self
  type Form
  inline def me: this.type = this
  def me2: this.type = this
  def dec(v: Form): Self
  def a(v: Form): Self = me.dec(v)
  def b(v: Form): Self = me2.dec(v)
