import caps.*

// A block passed to an inline method of an object which has an opaque type beside it
// is cast to its type as seen through the opaque proxy. Its exclusive parameter must
// not escape, as it may not where the call is not inlined.

object lib:
  opaque type Table = Vector[Int]

  object Table:
    class Builder extends Mutable:
      private var count: Int = 0
      update def put(key: Int): Unit = count += 1
      def result(): Vector[Int] = Vector.fill(count)(0)

    def build(lambda: Builder^ => Unit): Table =
      val builder: Builder^ = new Builder
      lambda(builder)
      builder.result()

    transparent inline def viaInline(lambda: Builder^ => Unit): Table = build(lambda)

import lib.Table

object Escape:
  def direct(): Unit =
    var later: () => Unit = () => ()
    Table.build { table => later = () => table.put(1) } // error
    later() // error

  def viaInline(): Unit =
    var later: () => Unit = () => ()
    Table.viaInline { table => later = () => table.put(1) } // error
    later() // error
