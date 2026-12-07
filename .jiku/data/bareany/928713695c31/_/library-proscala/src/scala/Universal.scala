package scala

import scala.annotation.{experimental, nowarn}

/** The universal members of `Any` and `AnyRef` which `-Zbare-any` hides, for the code
 *  which does need them.
 *
 *  Every reference inherits `wait`, `notify` and `notifyAll` from
 *  `java.lang.Object`, so every type has them as members, whatever it is for.
 *  Under `-Zbare-any` they are not found by a selection, `lock.wait()`, nor as
 *  the inherited `wait()` of an enclosing class, and their names are free for a
 *  type's own extension methods and dynamic members. Each method here is
 *  inlined to the call it replaces, and each parameter is inline too, so that
 *  the argument is the receiver itself and is checked as that, not as a value
 *  passed to a method:
 *
 *  ```scala
 *  Universal.synchronized(lock):                    // lock.synchronized:
 *    while queue.isEmpty do Universal.wait(lock)    //   lock.wait()
 *    Universal.notifyAll(lock)                      //   lock.notifyAll()
 *  ```
 *
 *  `toString`, `eq`, `ne`, `synchronized`, `getClass`, `equals` and
 *  `asInstanceOf` are hidden likewise, `toString` and `equals` on every type.
 *
 *  `clone` and `finalize` are hidden too, and have no method here: they are
 *  `protected`, so only a class's own code could call them, as it still can
 *  through `super`.
 */
@experimental
object Universal:

  /** `value.wait()`: waits until another thread notifies `value`'s monitor, which
   *  the current thread must own.
   */
  inline def wait(inline value: AnyRef): Unit = value.wait()

  /** `value.wait(millis)`: as `wait(value)`, for at most `millis` milliseconds. */
  inline def wait(inline value: AnyRef, inline millis: Long): Unit = value.wait(millis)

  /** `value.wait(millis, nanos)`: as `wait(value)`, for at most `millis`
   *  milliseconds and `nanos` nanoseconds.
   */
  inline def wait(inline value: AnyRef, inline millis: Long, inline nanos: Int): Unit =
    value.wait(millis, nanos)

  /** `value.notify()`: wakes one thread waiting on `value`'s monitor, which the
   *  current thread must own.
   */
  inline def notify(inline value: AnyRef): Unit = value.notify()

  /** `value.notifyAll()`: wakes every thread waiting on `value`'s monitor, which
   *  the current thread must own.
   */
  inline def notifyAll(inline value: AnyRef): Unit = value.notifyAll()

  /** `value.getClass`: the class of which `value` is an instance. */
  inline def getClass[T](inline value: T): Class[? <: T] = value.getClass.asInstanceOf[Class[? <: T]]

  /** `left.equals(right)`: equality as `left`'s class defines it, which is what
   *  `left == right` calls, unless `left` is `null` or a number.
   */
  @nowarn("cat=deprecation")
  inline def equals(inline left: Any, inline right: Any): Boolean = left.equals(right)

  /** `value.toString`: the text which `value`'s class gives it, or that of `Any`
   *  if it gives none.
   */
  inline def toString(inline value: Any): String = value.toString

  /** `left eq right`: whether the two references are to the same object. There
   *  is no `ne`: negate this.
   */
  inline def eq(inline left: AnyRef | Null, inline right: AnyRef | Null): Boolean = left eq right

  /** `lock.synchronized(body)`: evaluates `body` while holding `lock`'s monitor. */
  inline def synchronized[T](inline lock: AnyRef)(inline body: T): T = lock.synchronized(body)

  /** `value.asInstanceOf[T]`: `value` as a `T`, which is checked only as far as
   *  `T`'s class is: a `ClassCastException` if `value` is not an instance of it,
   *  and nothing at all for `T`'s type arguments or for a `T` which is not a class.
   *
   *  The compiler puts the cast itself in place of a call, as soon as it has
   *  typed it, so that a macro which is given the call as an argument sees the
   *  cast, as it would have had `asInstanceOf` been written.
   */
  transparent inline def cast[T](inline value: Any): T = value.asInstanceOf[T]

end Universal
