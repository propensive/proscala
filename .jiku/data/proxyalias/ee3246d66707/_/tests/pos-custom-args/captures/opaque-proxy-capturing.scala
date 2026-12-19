// An opaque type seen through the proxy of an inlined given, `$proxy1.F64`, is the type
// `internal.F64`: the two differ in their prefixes only. Against `internal.F64^{...}`, with
// the capture set variable of an inferred type argument, the comparison followed the
// proxy's alias to `Double` and went no further.
trait Mul:
  type Self
  type Operand

object internal:
  opaque type F64 <: AnyVal = Double

  object F64:
    trait Widening[right] extends caps.Pure:
      object Multiplication extends Mul:
        type Self = F64
        type Operand = right

    object IntWidening extends Widening[Int]

    inline given intWidening: IntWidening.type = IntWidening

    transparent inline given multiplicable: [right] => (widening: Widening[right])
    =>  (Mul { type Self = F64; type Operand = right }) =
      widening.Multiplication

import internal.*

extension [left](value: left)
  inline def times[right](right: right)(using mul: Mul { type Self = left; type Operand = right }): left = value

def test(x: F64): F64 = x.times(2)
