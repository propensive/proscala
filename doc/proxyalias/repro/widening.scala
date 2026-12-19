import language.experimental.captureChecking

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
