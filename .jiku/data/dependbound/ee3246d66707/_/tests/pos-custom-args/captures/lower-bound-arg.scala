// An inferred type argument is related to its lower bound while its capture
// sets can still grow. `Tuple.apply[This >: this.type <: Tuple]` is such a
// parameter, and the calls of an inline method are checked as they are written.
extension (x: Tuple)
  def self1[This >: x.type <: Tuple]: This = x
  def self2[This >: x.type]: This = x
  inline def self3[This >: x.type <: Tuple]: This = x

class Box[+T]

class Spec[origin]:
  def a(x: (String, origin -> Any)) = x.self1
  def b(x: (String, origin -> Any)) = x.self2
  def c(x: (String, origin -> Any)) = x.self3
  def d(x: (String, origin -> Any)) = x(1)
  def e(x: (String, Box[origin => Any])) = x(1)
  def f(x: (String, Box[(y: origin) -> Any])) = x(1)
