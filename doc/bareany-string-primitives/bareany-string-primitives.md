# Hide the members of the primitive classes

Stops source code from finding the methods of `Int`, `Long`, `Short`, `Byte`, `Double`, `Float`, `Char` and `Boolean`, and the extension methods and conversions which stand in for them, leaving their names free for extension methods, with `scala.Primitive` as the explicit way to the operations.

Enabled by `-Zbare-primitives` ([zflags](../zflags/zflags.md)); without it, upstream's code runs at every site this patch touches. It hides by the same means as [bareany-string](../bareany-string/bareany-string.md), and adds the operations to the object which that patch introduced, hence its name. `scala.Primitive` ships in the supplementary `proscala-library` jar, not in `scala3-library`; see [compatibility.md](../compatibility.md).

## Context

The members of the primitive classes are the instructions of the JVM, with
the JVM's idea of what each should do when it cannot do what was asked:

```scala
def next(count: Int): Int = count + 1              // Int.MaxValue + 1 is Int.MinValue
def share(total: Int, people: Int) = total / people // throws for nobody
def index(offset: Long): Int = offset.toInt         // drops the bits which do not fit
def sorted(a: Double, b: Double) = a <= b           // false both ways round for a NaN
def magnitude(count: Int): Int = count.abs          // Int.MinValue.abs is negative
```

A library cannot offer better under the same names. A member always takes
precedence, so an extension method `+` on `Int` is never called, and the
compiler warns that it never will be. The alternative is a type of its own
for each kind of number, which every literal and every API of Java's and
Scala's then has to be converted to and from. That is the cost which
[bareany-string](../bareany-string/bareany-string.md) removes for text.

## How to reproduce

`safe.scala` gives `Int` a `+` which has no answer where the sum does not
fit, and a `/` which has none for zero:

```scala
extension (left: Int)
  infix def +(right: Int): Option[Int] =
    val sum = Primitive.+(Primitive.toLong(left), Primitive.toLong(right))
    if Primitive.toLong(Primitive.toInt(sum)) == sum then Some(Primitive.toInt(sum)) else None

  infix def /(right: Int): Option[Int] =
    if right == 0 then None else Some(Primitive./(left, right))

println(s"${Int.MaxValue + 1} ${1 + 2} ${7 / 0} ${7 / 2}")
```

With `-Zbare-primitives` this prints `None Some(3) None Some(3)`. Without it
the members are called, and it gets as far as the division by zero. An
operation with no extension method in scope is an error under the flag:

```
-- Error: direct.scala:1:34 ----------------------------------------------------
1 |def next(count: Int): Int = count + 1
  |                            ^^^^^^^
  |                      + is a member of Int, which -Zbare-primitives hides;
  |                      call scala.Primitive.+ instead
```

## The solution

The filter which `-Zbare-any` applies to the alternatives of a selection,
and to which `-Zbare-string` added the methods of `String`, gets a fourth
set. `Definitions` says what is in it:

```scala
def isHiddenPrimitive(sym: Symbol)(using Context): Boolean =
  val owner = sym.maybeOwner
  owner.isPrimitiveValueClass && owner != UnitClass
  && sym.is(Method) && !sym.isConstructor
  && sym.name != nme.EQ && sym.name != nme.NE && sym.name != nme.getClass_
  && sym != Boolean_&& && sym != Boolean_|| && sym != Boolean_!
```

That is every method of the eight classes, with three kinds of exception.
`==` and `!=` are [`-Zbare-equality`](../bareany-equality/bareany-equality.md)'s
to hide, and `getClass` is a universal member. `&&`, `||` and `!` stay
because the compiler knows them by their symbols while it types: the second
operand of `text != null && text.length > 0` is typed knowing what the first
established, and an extension method `&&` would have both its arguments typed
before it was chosen.

Three things would otherwise provide a hidden member, and are not tried
under the flag where a member is sought (`Implicits`, in the search for a
view):

- **`Predef`'s wrappers**, `intWrapper` and the other seven, which are where
  `n.abs` and `0 until n` come from in the library of the LTS line;
- **each class's companion**, which has extension methods for the same
  purpose in later libraries, and the conversions to the wider classes
  (`Int.int2long`), by which `n + 1` would otherwise be found on a `Long`;
- **`Predef`'s boxing conversions**, `int2Integer` and the like, which give a
  value the members of `java.lang.Integer`.

The boxing conversions still convert a value where its box is expected, and
the widening of a number where a wider one is expected (`val wide: Long =
count`), which is no member, is as before. So is the sign of a literal.

### The operations

`String`'s members are reached through inline methods of `scala.Primitive`
which forward to them. That will not do for the primitive classes: `+` alone
has forty-nine alternatives across the seven numeric ones, and the result of
each is a different type. So `scala.Primitive` has one method for each
operation,

```scala
transparent inline def +(inline left: AnyVal, inline right: AnyVal): AnyVal
transparent inline def toLong(inline value: AnyVal): Long
```

and the compiler puts the operation itself in place of a call, as it does
the comparison for `Universal.equal`. It is the alternative of the first
operand's class which takes the class of the second, as overloading
resolution would have chosen had `left + right` been written
(`Inlines.primitiveOperation`):

```scala
receiver.tpe.widen.member(name).alternatives.map(_.symbol).find: alt =>
  alt.owner == owner && alt.is(Method)
  && alt.info.firstParamTypes.map(_.classSymbol) == arguments.map(classOf)
```

So `Primitive.+(count, 1L)` is a `Long`, `Primitive.+(1, 2)` is the constant
`3`, and a call whose operands have no such operation is an error:

```
scala.Primitive.+ is not an operation of a primitive class on Int and Boolean
```

The substitution is made where the call is typed, also in the body of an
inline method, where a call of an inline method is not otherwise expanded.
That is what lets an extension method keep a primitive operation's
behaviour exactly, constant folding included:

```scala
extension (left: Int)
  transparent inline infix def *(inline right: Int): Int = Primitive.*(left, right)

val six: 6 = 2 * 3
```

The operations are `+`, `-`, `*`, `/`, `%`, the four comparisons, `&`, `|`,
`^`, the three shifts, and the seven conversions `toByte` to `toDouble`. A
method `unary_-` may not have a parameter, so the three prefix operators are
`Primitive.positive`, `negative` and `complement`.

### What else still sees the members

As under `-Zbare-any`: Java sources, methods which the compiler writes, and
code being inlined, which was typed where it was written. A library compiled
without the flag, the standard library among them, is unaffected, as is the
code which its inline methods and macros expand to.

What the flag does not reach:

- **Code compiled without the flag.** There the members win, so an extension
  method of a member's name means one thing to a module compiled with the
  flag and another to one compiled without.
- **Conditions.** `&&`, `||` and `!` are as before, for the reason above.
- **Implicit widening.** An `Int` is still a `Long` or a `Double` where one
  is expected, with the loss of precision that `Int` to `Float` has.
- **Compile time.** Each use of an operator which is an inline extension
  method is an expansion, where the member was a selection.

The flag changes which programs are accepted, and which method an operator
on a primitive value calls; nothing about what is pickled differs but for
that call, so code compiled with it and without it links freely.
