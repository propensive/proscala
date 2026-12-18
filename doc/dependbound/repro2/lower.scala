import language.experimental.captureChecking

extension (x: Tuple)
  def self[This >: x.type <: Tuple]: This = x

class Spec[origin]:
  def a(x: (String, origin -> Any)) = x.self
  def b(x: (String, origin -> Any)) = x(1)
