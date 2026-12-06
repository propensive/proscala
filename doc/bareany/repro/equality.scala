case class Point(x: Int, y: Int)

def same(left: Point, right: Point): Boolean = left.equals(right)
def kind(point: Point): String = point.getClass.getName
