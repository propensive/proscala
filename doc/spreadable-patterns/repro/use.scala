import defs.*

sealed trait Term
case class Name(text: String) extends Term
case class Call(function: Term, arguments: Series[Term]) extends Term

// The sequence is the last component of a product...
object Apply:
  def unapplySeq(call: Call): (Term, Series[Term]) = (call.function, call.arguments)

// ...the whole result...
object Arguments:
  def unapplySeq(call: Call): Series[Term] = call.arguments

// ...or either of those, in an `Option`.
object Applied:
  def unapplySeq(term: Term): Option[(Term, Series[Term])] = term match
    case call: Call => Some((call.function, call.arguments))
    case _          => None

// `Chain` is not a `Seq` underneath, so `spread` is called.
object Links:
  def unapplySeq(text: String): Option[Chain[String]] =
    if text.isEmpty then None else Some(Chain(text.split('.').toList))

def describe(term: Term): String = term match
  case Apply(Name(function), Name(first), rest*) => s"$function($first, +${rest.length})"
  case Applied(Name(function))                   => s"$function()"
  case Arguments(_, _*)                          => "applied"
  case _                                         => "other"

@main def Test =
  val f = Name("f")
  val results = List(
    describe(Call(f, Series(Name("a"), Name("b"), Name("c")))),
    describe(Call(f, Series())),
    describe(Call(Call(f, Series()), Series(f))),
    describe(f),
    "a.b.c" match { case Links(head, tail*) => s"$head+${tail.length}" },
    "" match { case Links(_*) => "some"; case _ => "none" })
  println(results.mkString("; "))
