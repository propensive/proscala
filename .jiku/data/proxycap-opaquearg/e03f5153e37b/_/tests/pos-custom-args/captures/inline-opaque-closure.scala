import caps.*

// Blocks passed to an inline method through a cast to an opaque proxy's view of their
// type are checked as blocks passed to an ordinary method are: these are all fine.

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
    transparent inline def pure(lambda: Builder^ -> Unit): Table = build(lambda)

import lib.Table

object Fine:
  def plain(): Table = Table.viaInline { table => table.put(1) }

  def capturing(): Int =
    var count = 0
    Table.viaInline { table => table.put(1); count += 1 }
    count

  def named(): Table =
    val fill: Table.Builder^ => Unit = table => table.put(2)
    Table.viaInline(fill)

  def method(table: Table.Builder^): Unit = table.put(3)
  def eta(): Table = Table.viaInline(method)

  def pure(): Table = Table.pure { table => table.put(4) }
