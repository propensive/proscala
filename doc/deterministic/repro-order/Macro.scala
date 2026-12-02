package demo

import scala.quoted.*

object Macro:
  /** The names of the classes of the element types of the tuple type `tuple`,
   *  in the order in which a `Set` of their symbols gives them: the kind of
   *  thing a derivation macro does without a thought.
   */
  inline def names[tuple]: String = ${ namesMacro[tuple] }

  def namesMacro[tuple: Type](using Quotes): Expr[String] =
    import quotes.reflect.*
    val symbols: Set[Symbol] = TypeRepr.of[tuple].typeArgs.map(_.typeSymbol).toSet
    Expr(symbols.toList.map(_.name).mkString(" "))
