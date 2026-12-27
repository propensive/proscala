object Repro:
  def outcome(action: () => Unit): String =
    try Guard.attempt(action) catch case error: IllegalStateException => "not caught"

  def main(args: Array[String]): Unit =
    println(outcome(() => throw IndexOutOfBoundsException()))
    println(outcome(() => throw NegativeArraySizeException()))
    println(outcome(() => throw IllegalStateException()))
