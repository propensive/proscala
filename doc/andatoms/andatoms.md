# Two atoms which differ are not always two values

Stops an intersection of two singleton types with different names from being taken for empty, which made `.nn` on a union with an object cast the value to the union's other member.

## Context

The compiler keeps, for a type, its **atoms**: the singleton types a value of it
must or may be. `1 | 2` has the atoms `1` and `2`; `Termination.type` has one,
the object. They make unions of singletons cheap to compare, and they tell
`TypeComparer.lub` when one alternative of a union adds nothing to another.

The atoms of an intersection `A & B` were computed as the atoms `A` and `B`
share. For constants that is right: `1 & 2` has no value. It is wrong for
singletons in general, because two singleton types with different names can be
the same value. The comment on `glb`, in the same file, says so of
`x.type & y.type`: a pattern match against it "might succeed if `x` and `y`
happen to be the same ref at run time". An intersection whose operands share no
atom has an empty set of atoms, and an empty set reads as *no value at all*.

`.nn` is where this bites. With explicit nulls it is

```scala
extension [T](x: T | Null) transparent inline def nn: x.type & T
```

and for an argument which is not a stable path the inliner binds the argument
to a proxy and seals the expansion with a cast to the result type, with a
*skolem* `?1` standing for the argument. For an argument of type
`Packet | Termination.type | Null`, `T` is inferred as `Packet | Termination$`
(the object's class), and the type of the cast is

```
(?1 : Packet | Termination.type | Null) & (Packet | Termination$)
```

`glb` distributes the intersection over the union,
`lub(?1 & Packet, ?1 & Termination$)`. The atom of `?1` is `?1`; the atom of
`Termination$` is the object. They differ, so `?1 & Termination$` had no atoms,
`lub` dropped it as adding nothing, and the cast was to `?1 & Packet`: after
erasure, a cast to `Packet`.

## How to reproduce it

```scala
class Packet(val size: Int)
object Termination

class Member:
  def next: Packet | Termination.type | Null = Termination

  def receive(): Int = next.nn match
    case Termination    => -1          // "Unreachable case", and removed
    case packet: Packet => packet.size

@main def run(): Unit = println(s"received ${Member().receive()}")
```

With `-Yexplicit-nulls` an unpatched compiler, of any release from 3.9.0 on,
warns that the first case is unreachable, and the program fails:

```
java.lang.ClassCastException: class Termination$ cannot be cast to class Packet
```

Without the `match` there is not even the warning: `val p = next.nn` alone
fails the same way. [`repro/`](repro/README.md) has the files.

## The solution

In `Types.atoms`, the atoms of an intersection are those its operands share
only where every atom is one whose identity is certain: a constant, or a static
object or enum value. Otherwise the atoms of one operand are taken, which is an
upper bound on what the intersection can be, since any value of it is a value
of that operand:

```scala
case tp: AndType =>
  def distinct(atom: Type): Boolean = atom match
    case _: ConstantType => true
    case atom: TermRef => atom.symbol.isStatic && atom.symbol.isOneOf(Module | EnumVal)
    case _ => false
  (tp.tp1.atoms, tp.tp2.atoms) match
    case (Atoms.Range(lo1, hi1), Atoms.Range(lo2, hi2))
    if !(hi1.forall(distinct) && hi2.forall(distinct)) =>
      Atoms.Range(lo1 & lo2, if hi1.size <= hi2.size then hi1 else hi2)
    case (atoms1, atoms2) => atoms1 & atoms2
```

So `?1 & Termination$` keeps an atom, `lub` keeps the alternative, and the cast
is to a type which erases to `Object`. Intersections of constants, objects and
enum values are simplified exactly as before.

The patch is always on: it turns a program which fails at run time into one
which does what it says, and rejects nothing.

## Relevance to Soundness

Soundness compiles with explicit nulls, and its `Optional[value]` is a union
with a singleton, `value | Unset.type`; a sentinel object in a queue's element
type is the same shape. `syndesis.Mdns` reads its transport's queue with
`queue.take().nn` and matches the `Termination` object first:

```scala
def receive(): Packet raises Socket.Error = queue.take().nn match
  case Termination    => abort(Socket.Error(Socket.Error.Reason.Accept))
  case packet: Packet => packet
```

Until Proscala 1.7.0 the `proxyskolem` patch recorded no skolem for an inline
proxy in a capture-checked unit, so there was no sealing cast and Soundness was
never affected. From upstream #27643 that patch records the skolem as upstream
does, and closing a member of the bus failed with the `ClassCastException`
(issue 144). Any other `.nn` on such a union would have failed only when the
singleton arrived.
