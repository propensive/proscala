import scala.reflect.TypeTest

trait Circle

trait Shape { type Form }
class Round extends Shape
class Square extends Shape

given TypeTest[Shape, Shape { type Form = Circle }]:
  def unapply(shape: Shape): Option[shape.type & Shape { type Form = Circle }] =
    if shape.isInstanceOf[Round]
    then Some(shape.asInstanceOf[shape.type & Shape { type Form = Circle }])
    else None

def describe(shape: Shape): String = shape match
  case _: (Shape { type Form = Circle }) => "circle"
  case _                                 => "other"

@main def Test = println(s"${describe(Round())} ${describe(Square())}")
