import language.experimental.captureChecking
import caps.*

object lib:
  def either[C^](first: ->{C} Unit)(second: Int ->{C} Unit): Unit = first
  inline def inlined[C^](inline first: ->{C} Unit)(inline second: Int ->{C} Unit): Unit = first
