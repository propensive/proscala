//> using options -Zhuge-methods

import scala.annotation.nowarn

// HotSpot does not compile a method of more than 8000 bytes of bytecode. None of these is
// long as it is written: each call of an inline method is expanded where it stands.

class Sums:
  var total = 0L

  inline def four(inline n: Long): Unit =
    total += n; total += n + 1; total += n + 2; total += n + 3

  inline def sixteen(inline n: Long): Unit =
    four(n); four(n + 4); four(n + 8); four(n + 12)

  inline def many(inline n: Long): Unit =
    sixteen(n); sixteen(n + 16); sixteen(n + 32); sixteen(n + 48)
    sixteen(n + 64); sixteen(n + 80); sixteen(n + 96); sixteen(n + 112)

  def small(): Long =
    many(0)
    total

  def huge(): Long = // warn
    many(0); many(128); many(256); many(384); many(512); many(640); many(768); many(896)
    total

  @nowarn def quiet(): Long =
    many(0); many(128); many(256); many(384); many(512); many(640); many(768); many(896)
    total

  val function: Long => Long = (start: Long) => // warn
    total = start
    many(0); many(128); many(256); many(384); many(512); many(640); many(768); many(896)
    total

class Tally(start: Long): // warn
  var total = start
  val sums = Sums()
  sums.many(0); sums.many(128); sums.many(256); sums.many(384)
  sums.many(512); sums.many(640); sums.many(768); sums.many(896)

// A static initializer runs once, and is not reported.
object Table:
  val sums = Sums()
  sums.many(0); sums.many(128); sums.many(256); sums.many(384)
  sums.many(512); sums.many(640); sums.many(768); sums.many(896)
