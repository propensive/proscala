package lib
import language.experimental.captureChecking
import language.experimental.separationChecking

opaque type Arr[element] = scala.Array[element]

object Arr:
  inline def allocate(size: Int): Arr[Byte]^ = new scala.Array[Byte](size)
  def freeze[element](consume array: Arr[element]^): Arr[element]^{} =
    caps.unsafe.unsafeAssumePure(array)

  extension [element](array: Arr[element]^)
    def length: Int = (array: scala.Array[element]).length

inline def prefix(data: Arr[Byte], length: Int): Arr[Byte] =
  if length == data.length then data else Arr.freeze(Arr.allocate(length))
