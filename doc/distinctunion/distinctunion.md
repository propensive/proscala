# Unions of types which cannot be told apart

Under `-Zdistinct-unions`, the compiler warns where a union type is formed whose members a running program could not distinguish.

## Context

A value of type `A | B` says nothing about which of the two it is: the program
finds out by testing it. Scala nonetheless forms unions for which no test
exists:

```scala
def show(value: List[Int] | List[String]): String = value match
  case ints: List[Int]       => "numbers" // unchecked: both are `List` once erased
  case strings: List[String] => "words"
```

The same holds of two opaque types with one representation, and of `T | Foo`
wherever the abstract `T` may be instantiated to `Foo`. The union is accepted
where it is formed; the trouble appears later, at a match, if at all.

Soundness has a union of exactly this kind at its centre. `Optional[value]` is
`Unset | value`, where `Unset` is an opaque type represented as `null`:

```scala
opaque type Unset = Null
type Optional[value] = Unset | value

trait Iterator[element]:
  def next(): element | Exhausted   // `Exhausted` is opaque over `Null`, too
```

An `Iterator[Optional[Text]]` which yields `Unset` has yielded `Exhausted`: the
two are one value. `Optional[Optional[Text]]` is likewise just `Optional[Text]`.

## How to reproduce it

With `-Zdistinct-unions`, `repro/Indistinct.scala` reports one warning for
each reason there is, and `repro/Distinct.scala` none.

## The solution

A phase after typer, `CheckDistinctUnions`, looks at each union where it is
formed:

- where it is **written**, `A | B`;
- where an **alias** for a union is applied, `Optional[A]`: each argument which
  becomes a member is compared with the other members, before the union is
  simplified, which is the only moment at which `Optional[Optional[A]]` can be
  seen to collapse;
- where one is **inferred**, but only for what could not be seen where its
  parts were written: not an abstract member unless inference made the union
  on the spot, not two types of one class, which inference merely failed to
  merge, and not an `Optional[Optional[A]]`, which is what a method that maps
  an `Optional` has when it is given a function returning one.

Two members are distinct if a type test *or an equality check* separates every
value of one from every value of the other. Each is reduced to what its values
are at runtime:

| Member | Compared as |
| ------ | ----------- |
| a literal type, a module | that one value: `"ws" \| "wss"` is distinct |
| a reference, `x.type` | its type, but two references are distinct |
| a class type | its class, without type arguments (but an array keeps its element type) |
| an opaque type | its representation |
| an abstract type or type parameter | its upper bound |
| `Null` | `null` alone: a reference type is taken not to be null |

Two classes overlap unless no object can be an instance of both; a primitive
overlaps its box; and a union in which one member is a subtype of another is
left alone, being redundant rather than ambiguous.

```scala
case (Opaque(_, repr), _)    => overlaps(repr, shape2, boxed)
case (Abstract(_, bound), _) => overlaps(bound, shape2, boxed)
case (Lit(const1), Lit(const2)) => const1 == const2
case (Cls(cls1, elem1), Cls(cls2, elem2)) =>
  if elem1 != null && elem2 != null then overlaps(shape(elem1), shape(elem2), boxed = false)
  else classesOverlap(cls1, cls2, boxed)
```

### Unions with a class nobody else can name

`T | X` is accepted where the class `X` is local to a block or private to a
class, so that only code in the same compilation unit can name it, and nothing
within that scope instantiates the method or class which binds `T` with a type
that has instances of `X`:

```scala
def foo[T](value: T): Unit =
  case class Bar()
  val x: Option[T | Bar] = Some(value)   // no caller of `foo` can choose `Bar` for `T`
```

A call `foo[Bar](Bar())` or `foo[Any](…)` inside `foo` takes the exemption
away. The same rule accepts `medium | Done.type` with `private object Done`.
It is a rule about types, with two limits: a `Bar` passed as a type argument
to generic code elsewhere which calls back into `foo`, and a `Bar` which
escapes as a value of a supertype and comes back through `foo[Any]`.

### Accepting a union as it is

Most unions with an abstract type are meant. A bound which leaves the other
member out (`T <: AnyRef`, for `Unset`) needs nothing more; otherwise
`@unchecked` accepts the union, on a member or the whole type
(`(T | Foo) @unchecked`), or on the parameter, method or class it appears in.

On an alias for a union, `@unchecked type Optional[value] = Unset | value`, it
accepts an abstract type as the argument wherever the alias is applied. A type
which is known to collide is reported all the same: `Optional[Exhausted]`, or
a written `Optional[Optional[A]]`.

### Checking where the types are chosen

Generic code so accepted has only passed the question on: its union is sound
or not according to the types it is later given. `@distinct`, from
`proscala-library`, marks a method for which that matters, and each reference
to it is then checked with the types it is given there:

```scala
import scala.annotation.internal.distinct

@distinct def probe[key, value](map: Map[key, value], index: key): Optional[value]

probe(Map(1 -> "one"), 1)                   // Optional[String]
probe(Map(1 -> (Unset: Optional[Int])), 1)  // warning: Optional[Optional[Int]] collapses
```

On a method it checks every type parameter of the method, and every type
parameter and type member of its class, as the reference's prefix defines them;
on one type parameter or type member, that one alone. A reference which gives
an abstract type is not reported: it has passed the question on again. A
method which overrides a marked one is checked as it is, and a reference inside
a `transparent inline` method is checked where that method is called, with the
types it has there: so Soundness's `map.at(key)`, which expands to a call of
the `probe` of the instance it finds, is reported for a map of `Optional`s.

Without the flag the phase does not run, and the annotation does nothing.
