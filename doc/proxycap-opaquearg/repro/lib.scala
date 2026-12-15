package lib

import language.experimental.captureChecking
import language.experimental.separationChecking
import caps.*

opaque type Table = Array[Int]

object Table:
  class Builder extends Mutable:
    private var count: Int = 0
    update def put(key: Int): Unit = count += 1
    def result(): Array[Int] = new Array[Int](count)

  def build(lambda: Builder^ => Unit): Table =
    val builder: Builder^ = new Builder
    lambda(builder)
    builder.result()

  transparent inline def viaInline(lambda: Builder^ => Unit): Table = build(lambda)
