// Times `huge`, and `split`, which does the same additions.
object Timing:
  def time(name: String)(action: => Long): Unit =
    var result = 0L
    for _ <- 1 to 20000 do result += action       // long enough for HotSpot to compile what it will
    val start = System.nanoTime
    for _ <- 1 to 20000 do result += action
    println(s"$name: ${(System.nanoTime - start)/1000000}ms")

  def main(args: Array[String]): Unit =
    val sums = Sums()
    time("huge")(sums.huge())
    time("split")(sums.split())
