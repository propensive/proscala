package demo

object Verona:
  val romeo: Int = 1
  val juliet: Int = 2
  val mercutio: Int = 3
  val tybalt: Int = 4
  val benvolio: Int = 5
  val paris: Int = 6
  val capulet: Int = 7
  val montague: Int = 8
  val escalus: Int = 9
  val laurence: Int = 10
  def nurse(count: Int): Int = count
  def balthasar(count: Int): Int = count

object Mantua:
  export Verona.*
