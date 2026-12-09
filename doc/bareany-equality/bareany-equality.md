# bareany-equality

Under `-Zbare-equality`, `==`, `!=`, `hashCode` and `##` are no longer members of any type, and `equals` and `hashCode` cannot be overridden, so that equality is whichever extension method `==` is in scope, which can demand evidence that the two values may be compared.

## Context

`==` and `!=` are members of `Any`, so every pair of values can be compared,
and what the comparison does is fixed: numbers by value, and everything else
by `equals`, which for a class that does not define it is whether the two are
the same object. Two arrays with the same elements are different; so are two
mutable buffers; so, usually, are two functions. Scala's own answer is
`CanEqual` and `-language:strictEquality`, which decide *whether* a comparison
is allowed, but not *what it does*.

A library which wants to decide both — a typeclass which exists for the types
that have a meaningful equality, and which makes the comparison — cannot use
the operator, because a member always wins over an extension method:

```scala
extension [Left](left: Left)
  def ==[Right](right: Right)(using Comparable[Left, Right]): Boolean = …

1 == 2    // Int's own ==, and the extension method is never considered
```

This patch depends on [bareany](../bareany/bareany.md), which hides the other
universal members by the same means, but its flag is separate: either may be
passed without the other.

## How to reproduce it

```scala
trait Comparable[-Left, -Right]:
  def same(left: Left, right: Right): Boolean

object Comparable:
  given Comparable[Int, Int] = (left, right) => Universal.equal(left, right)
  given Comparable[Name, Name] = (left, right) => left.text.equalsIgnoreCase(right.text)

extension [Left](left: Left)
  def ==[Right](right: Right)(using comparable: Comparable[Left, Right]): Boolean =
    comparable.same(left, right)

final class Name(val text: String)

Name("Two") == Name("two")          // false: Any's ==
Array(1) == Array(1)                // false, and compiles
```

With `-Zbare-equality` the first is `true`, by `Comparable[Name, Name]`, and
the second is an error, as there is no `Comparable[Array[Int], Array[Int]]`.

## The solution

The members stay as they are, as the compiler's own code and compiled code
need them. A reference in source drops them from what it found, exactly as
`-Zbare-any` drops `toString`:

```scala
def isHiddenEquality(sym: Symbol)(using Context): Boolean =
  sym == Any_== || sym == Any_!=
  || (sym.name == nme.EQ || sym.name == nme.NE) && sym.owner.isPrimitiveValueClass
```

The second line is the primitive classes: `Int` and the others define a `==`
for each numeric type, which is what `1 == 2` and `1 == 2L` select, so those
are hidden too. A `==` which any other class defines is its own member, and
still wins.

What follows from that:

- **The extension method must be in lexical scope** — defined or imported
  where the comparison is written, or in a root import. One which could only
  be found through a given or a companion is not looked for, as with every
  hidden member: the member is still there for an implicit search to find, so
  every conversion would seem to provide it.
- **With none in scope the comparison is an error**, which names
  `scala.Universal.equal`.
- **A pattern which is a stable identifier is checked too.** The compiler
  already checks a literal or stable-identifier pattern by typing
  `pattern == selector`, so under the flag that needs the extension method and
  its evidence. Only the check changes: the comparison made when the pattern
  runs is still `Any`'s, whatever the extension method would have done, unless
  [`-Zbare-patterns`](../bareany-equality-patterns/bareany-equality-patterns.md)
  is passed too.
- **A pattern for a single value is not.** A literal (`null` is one), a
  reference to a constant, to an object or to an enum case matches the same
  values whatever equality the selector's type has: a literal or a constant is
  compared as the primitive or the string it is, and an object or an enum case
  is matched by being that object. Checking those would ask for evidence of
  every type that is ever matched on — of `Any`, to write `case None` against
  one — so `case 1`, `case "two"`, `case None` and `case Colour.Red` are
  accepted against a selector of any type, as they are without the flag.
- **Nothing the compiler writes is affected**: a case class's `equals`, a
  pattern's test, and code inlined from a library compiled without the flag.
  Nor is anything which calls `equals` itself, as a `HashMap` does.
- `CanEqual` is not consulted for a comparison which is an extension method.
- An extension method named `==` no longer gets the warning that it can never
  be selected.

### `Universal.equal`

`scala.Universal.equal(left, right)` is the comparison which was hidden, for
the instances which need it. It is not an ordinary inline method: as with
`Universal.cast`, the compiler puts `left == right` in place of the call as
soon as it is typed, choosing a primitive class's own `==` as overloading
resolution would have. So what the compiler knows about `==` it knows about
this:

```scala
Universal.equal(a, b)        // two Ints: if_icmpne, with no boxing
inline if Universal.equal(n, 0) then … else …    // decided at compile time
if Universal.equal(text, null) then 0 else text.length   // text is not null there
```

and it stays so where the call is in an inline method, and where it is
negated there, so that an inline `==` and `!=` written with it behave as the
members did under `-Yexplicit-nulls`. That holds too where nothing is inlined
yet, in the body of an inline method and in a quote: there the call, or the
call of a transparent inline `==` or `!=` whose body is one, is read for what
it will tell once it is the comparison.

```scala
inline def orEmpty(text: String | Null): String = if text == null then "" else text
```

There is no `Universal.unequal`: negate `equal`. `Universal.eq`, from
`bareany`, is still whether two references are the same object.

### Hashing

A hash is only as good as the equality it agrees with, so `hashCode` and `##`
are hidden with `==`, on every type and by the same means: a reference in
source finds neither, and is told of `Universal.hashCode(value)` and
`Universal.hash(value)` (which is `##`), for the code which must give a hash
to a collection of Java's. And a definition in source may override neither
`equals` nor `hashCode`, as `-Zbare-any` forbids overriding `toString`:

```scala
class Point(val x: Int):
  override def equals(that: Any): Boolean = …   // error
  override def hashCode: Int = x                // error
```

A case class is still given both by the compiler, and a class of Java's keeps
its own; collections which call them are unaffected.

The flag changes which programs are accepted and which method a comparison
calls; it changes nothing that is pickled.
