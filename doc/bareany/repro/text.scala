case class Point(x: Int, y: Int)

def describe(point: Point, other: Point): String =
  if point eq other then "the same point" else point.toString
