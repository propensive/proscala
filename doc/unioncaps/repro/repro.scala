import language.experimental.captureChecking
import language.experimental.separationChecking
object O:
  def m(): Int | Array[Int] = 1
  def use(): Int | Array[Int] =
    val r = m()
    r
