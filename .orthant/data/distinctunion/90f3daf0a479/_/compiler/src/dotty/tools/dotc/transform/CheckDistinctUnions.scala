package dotty.tools.dotc
package transform

import scala.collection.mutable

import ast.tpd
import ast.tpd.*
import core.*
import Constants.*, Contexts.*, Decorators.*, Flags.*, Symbols.*, Types.*
import MegaPhase.MiniPhase
import util.SrcPos
import util.Spans.Span

/** Warns where a union type is formed whose members a running program cannot
 *  tell apart: `List[Int] | List[String]`, which are one class once erased; two
 *  opaque types with the same representation; or `T | Foo`, where the abstract
 *  type `T` could be instantiated to `Foo`. Enabled by `-Zdistinct-unions`.
 *
 *  Two members are distinct if a type test or an equality check separates every
 *  value of one from every value of the other. A union is checked where it is
 *  formed: where it is written, where an alias for a union is applied, and
 *  where one is inferred.
 */
class CheckDistinctUnions extends MiniPhase:
  import CheckDistinctUnions.*

  override def phaseName: String = CheckDistinctUnions.name

  override def description: String = CheckDistinctUnions.description

  override def isEnabled(using Context): Boolean =
    config.Proscala.enabled(config.Proscala.DistinctUnions)

  override def prepareForUnit(tree: Tree)(using Context): Context =
    if !ctx.compilationUnit.isJava then Checker(tree).traverse(tree)
    ctx

end CheckDistinctUnions

object CheckDistinctUnions:
  val name = "checkDistinctUnions"
  val description = "check for unions of types which cannot be told apart at runtime"

  /** What the values of a type are at runtime, as far as telling them apart goes */
  private enum Shape:
    /** No values */
    case Empty
    /** One value, which an equality check recognizes */
    case Lit(const: Constant)
    /** The instance of a module class */
    case Mod(cls: Symbol)
    /** Instances of a class; `elem` is the element type of an array */
    case Cls(cls: Symbol, elem: Type | Null)
    case Both(left: Shape, right: Shape)
    case Either(left: Shape, right: Shape)
    /** An opaque type, with the shape of its representation */
    case Opaque(sym: Symbol, repr: Shape)
    /** An abstract type, with the shape of its upper bound */
    case Abstract(tp: Type, bound: Shape)
    /** A reference to one value, with the shape of its type */
    case Single(tp: Type, widened: Shape)
  import Shape.*

  /** Why two members of a union cannot be told apart */
  private enum Kind:
    case Abstract, Representation, Runtime, Absorbed

  private case class Overlap(kind: Kind, why: String)

  private def shape(tp: Type, fuel: Int = 24)(using Context): Shape =
    def top = Cls(defn.AnyClass, null)
    if fuel == 0 then top
    else tp.dealias match
      case tp: ConstantType =>
        if tp.value.tag == NullTag then Cls(defn.NullClass, null) else Lit(tp.value)
      case tp: TermRef if tp.symbol.is(Module) => Mod(tp.symbol.moduleClass)
      case tp: ThisType if tp.cls.is(ModuleClass) => Mod(tp.cls)
      case tp: SingletonType => Single(tp, shape(tp.underlying, fuel - 1))
      case tp: TypeRef =>
        val sym = tp.symbol
        if sym == defn.NothingClass then Empty
        else if sym.isClass then Cls(sym, null)
        else if sym.isOpaqueAlias then Opaque(sym, shape(tp.translucentSuperType, fuel - 1))
        else Abstract(tp, shape(tp.info.hiBound, fuel - 1))
      case tp: TypeParamRef => Abstract(tp, shape(tp.paramInfo.hiBound, fuel - 1))
      case tp: AppliedType =>
        val sym = tp.tycon.typeSymbol
        if sym == defn.ArrayClass && tp.args.nonEmpty then Cls(sym, tp.args.head)
        else if sym.isClass then Cls(sym, null)
        else if sym.isOpaqueAlias then Opaque(sym, shape(tp.translucentSuperType, fuel - 1))
        else Abstract(tp, shape(tp.superType, fuel - 1))
      case AndType(left, right) => Both(shape(left, fuel - 1), shape(right, fuel - 1))
      case OrType(left, right) => Either(shape(left, fuel - 1), shape(right, fuel - 1))
      case tp: MatchType =>
        val reduced = tp.tryNormalize
        if reduced.exists then shape(reduced, fuel - 1) else Abstract(tp, shape(tp.bound, fuel - 1))
      case tp: TypeBounds => Abstract(tp, shape(tp.hi, fuel - 1))
      case tp: HKTypeLambda => Abstract(tp, top)
      case tp: TypeProxy => shape(tp.underlying, fuel - 1)
      case _ => top

  private def isTop(cls: Symbol)(using Context): Boolean =
    cls == defn.AnyClass || cls == defn.MatchableClass || cls == defn.AnyKindClass

  private def wildApplied(cls: Symbol)(using Context): Type =
    val tparams = cls.typeParams
    if tparams.isEmpty then cls.typeRef else cls.typeRef.appliedTo(tparams.map(_ => WildcardType))

  private def derives(cls1: Symbol, cls2: Symbol)(using Context): Boolean =
    cls1.derivesFrom(cls2) || cls2.derivesFrom(cls1)

  /** Can a value be an instance of both classes? `boxed` is false for the
   *  elements of arrays, whose primitive elements are not boxed.
   */
  private def classesOverlap(cls1: Symbol, cls2: Symbol, boxed: Boolean)(using Context): Boolean =
    if cls1 == cls2 then true
    else if !boxed && (cls1.isPrimitiveValueClass || cls2.isPrimitiveValueClass) then
      false // an `Array[Any]` holds objects, so it is no `Array[Int]`
    else if isTop(cls1) || isTop(cls2) then true
    else if cls1 == defn.NullClass || cls2 == defn.NullClass then
      // `null` counts as a value of `Null` alone, with or without explicit nulls:
      // a reference type is taken not to be null, as it is everywhere else
      false
    else if derives(cls1, cls2) then true
    else
      def box(cls: Symbol) = if cls.isPrimitiveValueClass then defn.boxedClass(cls) else cls
      val (boxed1, boxed2) = (box(cls1), box(cls2))
      derives(boxed1, boxed2)
      || !TypeComparer.provablyDisjoint(wildApplied(boxed1), wildApplied(boxed2))

  private def overlaps(shape1: Shape, shape2: Shape, boxed: Boolean = true)(using Context): Boolean =
    if shape1 == Empty || shape2 == Empty then false
    else if shape1 == shape2 then true
    else (shape1, shape2) match
      case (Either(left, right), _) => overlaps(left, shape2, boxed) || overlaps(right, shape2, boxed)
      case (_, Either(left, right)) => overlaps(shape1, left, boxed) || overlaps(shape1, right, boxed)
      case (Both(left, right), _) => overlaps(left, shape2, boxed) && overlaps(right, shape2, boxed)
      case (_, Both(left, right)) => overlaps(shape1, left, boxed) && overlaps(shape1, right, boxed)
      case (Single(_, _), Single(_, _)) => false // two references: `eq` tells them apart
      case (Single(_, widened), _) => overlaps(widened, shape2, boxed)
      case (_, Single(_, widened)) => overlaps(shape1, widened, boxed)
      case (Opaque(_, repr), _) => overlaps(repr, shape2, boxed)
      case (_, Opaque(_, repr)) => overlaps(shape1, repr, boxed)
      // an array of an abstract element type may be an array of primitives
      case (Abstract(_, bound), _) => overlaps(bound, shape2, boxed = true)
      case (_, Abstract(_, bound)) => overlaps(shape1, bound, boxed = true)
      case (Lit(const1), Lit(const2)) => const1 == const2
      case (Mod(cls1), Mod(cls2)) => cls1 == cls2
      case (Lit(_), Mod(_)) | (Mod(_), Lit(_)) => false
      case (Lit(const), Cls(cls, _)) => classesOverlap(const.tpe.widen.classSymbol, cls, boxed)
      case (Cls(cls, _), Lit(const)) => classesOverlap(const.tpe.widen.classSymbol, cls, boxed)
      case (Mod(cls1), Cls(cls2, _)) => isTop(cls2) || cls1.derivesFrom(cls2)
      case (Cls(cls1, _), Mod(cls2)) => isTop(cls1) || cls2.derivesFrom(cls1)
      case (Cls(cls1, elem1), Cls(cls2, elem2)) =>
        if elem1 != null && elem2 != null then overlaps(shape(elem1), shape(elem2), boxed = false)
        else classesOverlap(cls1, cls2, boxed)
      case _ => true

  /** The members of a union, through aliases; none if it is marked `@unchecked` */
  private def atoms(tp: Type)(using Context): List[Type] = tp match
    case tp: AnnotatedType =>
      if tp.annot.symbol == defn.UncheckedAnnot then Nil else atoms(tp.parent)
    case OrType(left, right) => atoms(left) ::: atoms(right)
    case tp: TypeVar if tp.isInstantiated => atoms(tp.instanceOpt)
    case _ =>
      val dealiased = tp.dealiasKeepAnnots
      if dealiased ne tp then atoms(dealiased) else tp :: Nil

  /** The members of a union as they are written, without following aliases */
  private def members(tp: Type)(using Context): List[Type] = tp match
    case OrType(left, right) => members(left) ::: members(right)
    case _ => tp :: Nil

  /** Is `tp` a parameter of a type alias or a type lambda, which stands for the
   *  types it will be applied to? Those are checked where it is applied.
   */
  private def isPlaceholder(tp: Type)(using Context): Boolean = tp.stripped match
    case tp: TypeParamRef => true
    case tp: TypeRef =>
      val sym = tp.symbol
      sym.is(TypeParam) && !sym.owner.isClass && !sym.owner.isTerm
    case _ => false

  /** The classes and opaque types which `tp` is an instance of, by name */
  private def heads(tp: Type)(using Context): List[Symbol] = tp.dealias.stripped match
    case AndType(left, right) => heads(left) ::: heads(right)
    case tp: AppliedType => heads(tp.tycon)
    case tp: RefinedOrRecType => heads(tp.parent)
    case tp: TypeRef if tp.symbol.isClass || tp.symbol.isOpaqueAlias => tp.symbol :: Nil
    case _ => Nil

  /** The type parameter of a method or class which `tp` refers to, if any */
  private def typeParamOf(tp: Type)(using Context): Symbol = tp.stripped match
    case tp: TypeRef if tp.symbol.is(TypeParam) && (tp.symbol.owner.isClass || tp.symbol.owner.is(Method)) =>
      tp.symbol
    case _ => NoSymbol

  /** The class which `tp` is an instance of, or the module class of a module's
   *  singleton type, if only code in this compilation unit can name it: it is
   *  local to a block, or private to a class.
   */
  private def hiddenClassOf(tp: Type)(using Context): Symbol =
    val cls = tp.dealias.stripped match
      case tp: TermRef if tp.symbol.is(Module) => tp.symbol.moduleClass
      case tp: TypeRef if tp.symbol.isClass => tp.symbol
      case tp: AppliedType if tp.tycon.typeSymbol.isClass => tp.tycon.typeSymbol
      case _ => NoSymbol
    def isPrivate =
      val owner = cls.owner
      (cls.is(Private) || cls.is(ModuleClass) && cls.sourceModule.is(Private))
      && owner.isClass && !owner.is(Package) && !owner.isPackageObject
    if cls.exists && !cls.isAnonymousClass && (cls.isLocal || isPrivate) then cls else NoSymbol

  private class Checker(unit: Tree) extends TreeTraverser:
    private val reported = mutable.HashSet[(Span, String)]()
    private val sealedCache = mutable.HashMap[(Symbol, Symbol), Boolean]()

    // ---- the scope exemption ------------------------------------------------

    /** The symbols within which `cls` can be named */
    private def scopeRoots(cls: Symbol)(using Context): List[Symbol] =
      if cls.isLocal then
        var root = cls
        while !root.owner.isTerm do root = root.owner
        root = root.owner
        while root.owner.isTerm do root = root.owner
        root :: Nil
      else cls.owner :: cls.owner.linkedClass :: Nil

    /** Can `tparam` not be instantiated with a type that has instances of `cls`?
     *  That holds if every instantiation of the method or class binding `tparam`,
     *  within the scope where `cls` can be named, gives it a type which has no
     *  such instances: outside that scope no type has any.
     */
    private def sealedAgainst(tparam: Symbol, cls: Symbol)(using Context): Boolean =
      sealedCache.get((tparam, cls)) match
        case Some(result) => result
        case None =>
          sealedCache((tparam, cls)) = true // an instantiation with itself is safe
          val result = isSealedAgainst(tparam, cls)
          sealedCache((tparam, cls)) = result
          result

    private def isSealedAgainst(tparam: Symbol, cls: Symbol)(using Context): Boolean =
      val binder = tparam.owner
      val roots = scopeRoots(cls).filter(_.exists)
      val clsShape = if cls.is(ModuleClass) then Mod(cls) else Cls(cls, null)
      var safe = true

      def argSafe(arg: Type): Boolean = arg.dealias.stripped match
        case OrType(left, right) => argSafe(left) && argSafe(right)
        case AndType(left, right) => argSafe(left) || argSafe(right)
        case _: TypeParamRef => true // of a signature, whose applications are checked
        case arg =>
          val param = typeParamOf(arg)
          if param == tparam then true
          else if param.exists && !param.owner.isAnonymousFunction then sealedAgainst(param, cls)
          else !overlaps(shape(arg), clsShape)

      def isBinder(sym: Symbol): Boolean =
        sym == binder || sym.exists && sym.allOverriddenSymbols.contains(binder)

      val inTypes = new TypeAccumulator[Unit]:
        def apply(x: Unit, tp: Type): Unit = tp match
          case tp @ AppliedType(tycon, args) if tycon.typeSymbol == binder =>
            val index = binder.typeParams.indexOf(tparam)
            if index < 0 || index >= args.length || !argSafe(args(index)) then
              safe = false
            args.foreach(apply((), _))
          case _ => if safe then foldOver((), tp)

      val inTrees = new TreeTraverser:
        def inScope(using Context) = ctx.owner.ownersIterator.exists(roots.contains)
        def traverse(tree: Tree)(using Context): Unit =
          if safe then tree match
            case tree @ TypeApply(fun, args) if binder.is(Method) && isBinder(fun.symbol) =>
              if inScope then fun.tpe.widen match
                case poly: PolyType =>
                  val index = poly.paramNames.indexOf(tparam.name)
                  if index >= 0 && index < args.length && !argSafe(args(index).tpe) then
                    safe = false
                case _ =>
                  safe = false
              fun match
                case Select(qual, _) => traverse(qual)
                case _: Ident => ()
                case _ => traverse(fun)
              args.foreach(traverse)
            case tree: RefTree if binder.is(Method) && tree.isTerm && isBinder(tree.symbol) =>
              // a reference which is not applied to types: it could be applied to any
              if inScope then
                safe = false
              traverseChildren(tree)
            case tree: Tree if tree.isType && binder.isClass =>
              if inScope then inTypes((), tree.tpe)
              traverseChildren(tree)
            case _ => traverseChildren(tree)

      if binder.is(Method) && binder.allOverriddenSymbols.nonEmpty then false
      else
        inTrees.traverse(unit)
        safe
    end isSealedAgainst

    private def exempt(tp1: Type, tp2: Type)(using Context): Boolean =
      def oneWay(tp1: Type, tp2: Type) =
        val tparam = typeParamOf(tp1)
        tparam.exists && {
          val cls = hiddenClassOf(tp2)
          cls.exists && sealedAgainst(tparam, cls)
        }
      oneWay(tp1, tp2) || oneWay(tp2, tp1)

    // ---- comparing two members ----------------------------------------------

    private def overlap(tp1: Type, tp2: Type, absorbs: Boolean)(using Context): Option[Overlap] =
      if tp1.isErroneous || tp2.isErroneous || isPlaceholder(tp1) || isPlaceholder(tp2) then None
      else if (tp1 frozen_<:< tp2) || (tp2 frozen_<:< tp1) then
        if absorbs && !tp1.isInstanceOf[ConstantType] && (tp1 frozen_<:< tp2) && (tp2 frozen_<:< tp1) then
          Some(Overlap(Kind.Absorbed, i"$tp1 is a member of the union already, and the two collapse into one"))
        else None // one member includes the other: redundant, but not ambiguous
      else
        val (shape1, shape2) = (shape(tp1), shape(tp2))
        if !overlaps(shape1, shape2) || exempt(tp1, tp2) then None
        else Some(explain(tp1, shape1, tp2, shape2))

    private def explain(tp1: Type, shape1: Shape, tp2: Type, shape2: Shape)(using Context): Overlap =
      def find[T](shape: Shape)(pick: PartialFunction[Shape, T]): Option[T] =
        pick.lift(shape).orElse:
          shape match
            case Both(left, right) => find(left)(pick).orElse(find(right)(pick))
            case Either(left, right) => find(left)(pick).orElse(find(right)(pick))
            case Opaque(_, repr) => find(repr)(pick)
            case Single(_, widened) => find(widened)(pick)
            case _ => None
      def abstractIn(shape: Shape) = find(shape) { case Abstract(tp, _) => tp }
      def opaqueIn(shape: Shape) = find(shape) { case Opaque(sym, _) => sym }
      def opaqueWhy(sym: Symbol, tp: Type) =
        val repr = tp.dealias.stripped match
          case tp: TypeRef if tp.symbol == sym => tp.translucentSuperType
          case tp: AppliedType if tp.tycon.typeSymbol == sym => tp.translucentSuperType
          case _ => NoType
        if repr.exists then i"$sym is opaque, and its values are those of $repr"
        else i"$sym is opaque, and its values are those of another type"
      abstractIn(shape1).map((_, tp2)).orElse(abstractIn(shape2).map((_, tp1))) match
        case Some((tp, other)) =>
          Overlap(Kind.Abstract, i"$tp is abstract, and could be instantiated to a type with values of $other")
        case None =>
          opaqueIn(shape1).map((_, tp1)).orElse(opaqueIn(shape2).map((_, tp2))) match
            case Some((sym, tp)) => Overlap(Kind.Representation, opaqueWhy(sym, tp))
            case None =>
              (shape1, shape2) match
                case (Cls(cls1, elem1), Cls(_, elem2)) if elem1 != null && elem2 != null =>
                  Overlap(Kind.Runtime, i"an array of $elem1 can be an array of $elem2")
                case (Cls(cls1, _), Cls(cls2, _)) if cls1 == cls2 =>
                  Overlap(Kind.Runtime, i"both are instances of $cls1, whose type arguments are erased")
                case _ =>
                  Overlap(Kind.Runtime, i"one value can be an instance of both")

    private def warn(tp1: Type, tp2: Type, overlap: Overlap, pos: SrcPos)(using Context): Unit =
      if reported.add((pos.span, overlap.why)) then
        report.warning(
          em"$tp1 and $tp2 cannot be told apart at runtime as members of a union: ${overlap.why}", pos)

    /** Check the groups of members pairwise, reporting one overlap for each pair
     *  of groups, at the position of the later one.
     */
    private def checkGroups(groups: List[(List[Type], SrcPos)], accept: Kind => Boolean,
        sameHead: Boolean = true, absorbs: Boolean = false)(using Context): Unit =
      var rest = groups
      while rest.nonEmpty do
        val (atoms1, _) = rest.head
        for (atoms2, pos) <- rest.tail do
          val found =
            atoms1.iterator.flatMap: atom1 =>
              atoms2.iterator.flatMap: atom2 =>
                if !sameHead && heads(atom1).exists(heads(atom2).contains) then None
                else overlap(atom1, atom2, absorbs).filter(o => accept(o.kind)).map((atom1, atom2, _))
            .nextOption()
          for (atom1, atom2, overlap) <- found do warn(atom1, atom2, overlap, pos)
        rest = rest.tail

    // ---- applications of an alias for a union -------------------------------

    /** If `tycon` is an alias for a union with its parameters among the members,
     *  the lambda and those members.
     */
    private def unionAlias(tycon: Type)(using Context): Option[(HKTypeLambda, List[Type])] = tycon match
      case tycon: TypeRef if !tycon.symbol.isClass && !tycon.symbol.isOpaqueAlias =>
        tycon.info match
          case TypeAlias(lambda: HKTypeLambda) =>
            val parts = members(lambda.resType.dealias).flatMap(part => members(part.dealias))
            if parts.lengthCompare(1) > 0 && parts.exists(lambda.paramRefs.contains) then Some((lambda, parts))
            else None
          case _ => None
      case _ => None

    /** Check each argument which becomes a member of the union against the
     *  other members, as they are with the arguments in place.
     */
    private def checkApplied(lambda: HKTypeLambda, parts: List[Type], args: List[Type],
        positions: List[SrcPos], accept: Kind => Boolean, sameHead: Boolean = true)(using Context): Unit =
      if args.hasSameLengthAs(lambda.paramRefs) && !args.exists(_.isInstanceOf[TypeBounds]) then
        val indexed = parts.zipWithIndex
        for
          (part, index) <- indexed
          param = lambda.paramRefs.indexOf(part)
          if param >= 0
        do
          val argAtoms = atoms(args(param))
          val found =
            indexed.iterator.flatMap: (other, otherIndex) =>
              val otherParam = lambda.paramRefs.indexOf(other)
              if otherIndex == index || otherParam >= 0 && otherIndex < index then Iterator.empty
              else
                val otherAtoms = atoms(other.substParams(lambda, args))
                if otherAtoms.isEmpty then Iterator.empty
                else
                  argAtoms.iterator.flatMap: atom1 =>
                    otherAtoms.iterator.flatMap: atom2 =>
                      if !sameHead && !(atom1 =:= atom2) && heads(atom1).exists(heads(atom2).contains) then None
                      else overlap(atom1, atom2, absorbs = true).filter(o => accept(o.kind)).map((atom1, atom2, _))
            .nextOption()
          for (atom1, atom2, overlap) <- found do warn(atom1, atom2, overlap, positions(param))

    // ---- references to methods marked `@distinct` ---------------------------

    private var distinctAnnot: Symbol | Null = null

    private def distinctAnnotation(using Context): Symbol =
      if distinctAnnot == null then
        distinctAnnot = getClassIfDefined("scala.annotation.internal.distinct")
      distinctAnnot.nn

    private val markedCache = mutable.HashMap[Symbol, Boolean]()

    private def isDistinct(sym: Symbol)(using Context): Boolean =
      sym.hasAnnotation(distinctAnnotation)

    /** Is the method `sym` marked, or a method which it overrides? An override
     *  answers for what it overrides: it is the override which a reference
     *  names, once the receiver is known precisely.
     */
    private def isDistinctMethod(sym: Symbol)(using Context): Boolean =
      isDistinct(sym) || sym.owner.isClass && sym.allOverriddenSymbols.exists(isDistinct)

    /** Is `sym` a method marked `@distinct`, or with a type parameter of its own
     *  or of its class which is?
     */
    private def isMarked(sym: Symbol)(using Context): Boolean =
      sym.exists && sym.is(Method) && distinctAnnotation.exists
      && markedCache.getOrElseUpdate(sym,
        isDistinctMethod(sym)
        || sym.paramSymss.exists(_.exists(param => param.isType && isDistinct(param)))
        || sym.owner.isClass && sym.owner.typeParams.exists(isDistinct)
        || sym.owner.isClass && sym.owner.info.decls.exists(decl => decl.isType && isDistinct(decl)))

    /** The type arguments which `tree`, an application of a method, gives it:
     *  one list for each clause of type parameters.
     */
    private def typeArgs(tree: Tree): List[List[Type]] = tree match
      case TypeApply(fun, args) => typeArgs(fun) :+ args.map(_.tpe)
      case Apply(fun, _) => typeArgs(fun)
      case _ => Nil

    private def reference(tree: Tree): Tree = tree match
      case TypeApply(fun, _) => reference(fun)
      case Apply(fun, _) => reference(fun)
      case _ => tree

    /** Check the unions in the signature of a method marked `@distinct`, with
     *  the types which this reference to it gives its type parameters and those
     *  of its class. Only what those types bring about is reported: a member
     *  which is still abstract is the business of whoever instantiates it.
     */
    private def checkMarked(tree: Tree, pos: SrcPos)(using Context): Unit =
      val sym = tree.symbol
      val prefix = reference(tree).tpe match
        case ref: NamedType => ref.prefix
        case _ => NoPrefix
      val all = isDistinctMethod(sym)
      var args = typeArgs(tree)
      var polys: List[(PolyType, List[Type])] = Nil
      var declared: List[Type] = Nil
      var complete = true

      def collect(info: Type): Unit = info match
        case info: PolyType =>
          args match
            case clause :: rest if clause.hasSameLengthAs(info.paramRefs) =>
              polys = (info, clause) :: polys
              args = rest
            case _ => complete = false
          collect(info.resType)
        case info: MethodType =>
          declared = info.paramInfos ::: declared
          collect(info.resType)
        case info: ExprType => collect(info.resType)
        case info => declared = info :: declared
      collect(sym.info)

      def paramSym(ref: TypeParamRef): Symbol =
        sym.paramSymss.flatten.find(param => param.isType && param.name == ref.paramName).getOrElse(NoSymbol)

      /** Does `tp` mention a type parameter which is to be checked here? */
      def relevant(tp: Type): Boolean = tp.existsPart:
        case ref: TypeParamRef => polys.exists(_._1 eq ref.binder) && (all || isDistinct(paramSym(ref)))
        case ref: TypeRef =>
          val param = ref.symbol
          if param.is(TypeParam) then param.owner.isClass && (all || isDistinct(param))
          else // a type member of the method's class, which the prefix may define
            !param.isClass && ref.prefix.isInstanceOf[ThisType] && (all || isDistinct(param))
        case _ => false

      def supplied(tp: Type): Type =
        val substituted = polys.foldLeft(tp): (tp, poly) =>
          tp.substParams(poly._1, poly._2)
        if prefix.exists && sym.owner.isClass then substituted.asSeenFrom(prefix, sym.owner) else substituted

      val accept = (kind: Kind) => kind != Kind.Abstract

      val traverser = new TypeTraverser:
        def traverse(tp: Type): Unit = tp match
          case tp: OrType =>
            val parts = members(tp)
            if parts.exists(relevant) then
              val groups = parts.map(part => (atoms(supplied(part)), pos))
              // a pair is reported if the types given could have made it
              var rest = parts.zip(groups)
              while rest.nonEmpty do
                val (part1, group1) = rest.head
                for (part2, group2) <- rest.tail if relevant(part1) || relevant(part2) do
                  checkGroups(group1 :: group2 :: Nil, accept, absorbs = true)
                rest = rest.tail
            parts.foreach(traverse)
          case tp @ AppliedType(tycon, targs) =>
            for (lambda, parts) <- unionAlias(tycon) if targs.exists(relevant) do
              checkApplied(lambda, parts, targs.map(supplied), targs.map(_ => pos), accept)
            traverseChildren(tp)
          case tp: AnnotatedType => traverse(tp.parent)
          case _ => traverseChildren(tp)

      declared.foreach(traverser.traverse)
    end checkMarked

    // ---- inferred types -----------------------------------------------------

    /** Check the unions in an inferred type, for what was not to be seen where
     *  their parts were written. An abstract member is reported only in a union
     *  which inference made here: any other came from a signature. Two types of
     *  one class or opaque type are not reported: inference did not choose to
     *  combine them, but failed to merge them. Nor is a member which an alias
     *  absorbs, as where a method which maps an `Optional` is given a function
     *  which returns one.
     */
    private def checkInferred(tp: Type, pos: SrcPos)(using Context): Unit =
      if !tp.isErroneous then
        val traverser = new TypeTraverser:
          def traverse(tp: Type): Unit = tp match
            case tp: OrType =>
              val parts = members(tp)
              checkGroups(parts.map(part => (atoms(part), pos)),
                kind => kind != Kind.Abstract || tp.isSoft, sameHead = false)
              parts.foreach(traverse)
            case tp @ AppliedType(tycon, args) =>
              for (lambda, parts) <- unionAlias(tycon) do
                checkApplied(lambda, parts, args, args.map(_ => pos),
                  kind => kind != Kind.Abstract && kind != Kind.Absorbed, sameHead = false)
              traverseChildren(tp)
            case tp: AnnotatedType => traverse(tp.parent)
            case _ => traverseChildren(tp)
        traverser.traverse(tp)

    // ---- the trees ----------------------------------------------------------

    private def isUnion(tree: Tree)(using Context): Boolean = tree match
      case AppliedTypeTree(tpt, _ :: _ :: Nil) => tpt.symbol == defn.orType
      case _ => false

    private def leaves(tree: Tree)(using Context): List[Tree] = tree match
      case AppliedTypeTree(_, left :: right :: Nil) if isUnion(tree) => leaves(left) ::: leaves(right)
      case _ => tree :: Nil

    private def isUnchecked(tp: Type)(using Context): Boolean = tp match
      case tp: AnnotatedType => tp.annot.symbol == defn.UncheckedAnnot
      case _ => false

    def traverse(tree: Tree)(using Context): Unit = tree match
      case tree: MemberDef if tree.symbol.hasAnnotation(defn.UncheckedAnnot) => ()
      case tree: Annotated if isUnchecked(tree.tpe) => ()
      case tree: Annotated if tree.isType => traverse(tree.arg) // not a capture set
      case tree: Inlined if !tree.call.isEmpty =>
        // Inlined code was checked where it was written, but for its references
        // to methods marked `@distinct`, which now have the types of this call.
        if distinctAnnotation.exists then
          val pos = tree.srcPos
          val inInlined = new TreeTraverser:
            def traverse(tree: Tree)(using Context): Unit = tree match
              case tree: TypeApply if isMarked(tree.fun.symbol) =>
                checkMarked(tree, pos)
                traverseChildren(tree)
              case tree: RefTree if tree.isTerm && isMarked(tree.symbol) =>
                checkMarked(tree, pos)
                traverseChildren(tree)
              case _ => traverseChildren(tree)
          inInlined.traverse(tree.expansion)
          tree.bindings.foreach(inInlined.traverse)
      case tree: AppliedTypeTree if isUnion(tree) =>
        val parts = leaves(tree)
        checkGroups(parts.map(part => (atoms(part.tpe), part.srcPos)), _ => true)
        parts.foreach(traverse)
      case tree @ AppliedTypeTree(tpt, args) =>
        for (lambda, parts) <- unionAlias(tpt.tpe) do
          // `@unchecked` on the alias accepts an abstract type as its argument,
          // wherever it is applied: not a type which is known to collide
          val trusted = tpt.tpe.typeSymbol.hasAnnotation(defn.UncheckedAnnot)
          checkApplied(lambda, parts, args.map(_.tpe), args.map(_.srcPos),
            kind => !trusted || kind != Kind.Abstract)
        traverseChildren(tree)
      case tree: ValOrDefDef =>
        if tree.tpt.isInstanceOf[InferredTypeTree] && !tree.symbol.is(Synthetic) then
          checkInferred(tree.tpt.tpe, tree.namePos)
        traverseChildren(tree)
      case tree @ TypeApply(fun, args) =>
        if isMarked(fun.symbol) then checkMarked(tree, reference(tree).srcPos)
        for arg <- args if arg.isInstanceOf[InferredTypeTree] do checkInferred(arg.tpe, tree.srcPos)
        traverseChildren(tree)
      case tree: RefTree if tree.isTerm && isMarked(tree.symbol) =>
        checkMarked(tree, tree.srcPos)
        traverseChildren(tree)
      case _ => traverseChildren(tree)
  end Checker

end CheckDistinctUnions
