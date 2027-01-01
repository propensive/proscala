# Hide the members of `String`

Stops source code from finding the methods which `java.lang.String` declares, the views in `Predef` which make a `String` a collection of characters, and the interpolators `s`, `raw` and `f` of `StringContext`, leaving their names free for extension methods, with `scala.Primitive` as the explicit way to call them.

Enabled by `-Zbare-string` ([zflags](../zflags/zflags.md)); without it, upstream's code runs at every site this patch touches. It hides by the same means as [bareany](../bareany/bareany.md), whose hooks it shares. `scala.Primitive` ships in the supplementary `proscala-library` jar, not in `scala3-library`; see [compatibility.md](../compatibility.md).

## Context

A `String` in Scala is Java's class, with Java's interface, and much of that
interface is a trap:

```scala
def initial(name: String): Char = name.charAt(0)        // throws for ""
def width(name: String): Int = name.length              // UTF-16 code units, not characters
def fields(line: String) = line.split("|")              // a regular expression: every character
def shout(name: String) = name.toUpperCase              // "TITLE" or "TİTLE", by the machine's locale
def encode(name: String) = name.getBytes                // in whichever charset the machine has
```

`Predef` adds more, by converting a `String` to a collection of characters
wherever a member is missing: `name.head` and `name(0)` throw as `charAt`
does, and `name.toInt` throws for text which is not a number.

And `s"$value"` makes a `String` of anything at all, by its `toString`: an
`Option`, an array, a password.

None of this can be put right by a library, because a member always takes
precedence: an extension method `length` on `String` is never called, and the
compiler warns that it never will be. So a library which wants a text type
with a sound interface has to make a new type. Soundness does:

```scala
opaque type Text = String

extension (text: Text)
  def length: Int = ...                    // chosen, as `Text` has no members
```

The cost is that there are then two types for one thing. Every literal is a
`String` until it is converted (`"hello".tt`), every Java or Scala API takes
or returns the other one (`text.s`), and every typeclass wants an instance
for each.

## How to reproduce

`text.scala` gives `String` itself the safe methods, and calls them on a text
whose second character takes two code units:

```scala
extension (text: String)
  def length: Int = Primitive.codePointCount(text, 0, Primitive.length(text))

  def charAt(index: Int): Option[Char] =
    if index < 0 || index >= Primitive.length(text) then None
    else Some(Primitive.charAt(text, index))

val text = "a\uD83D\uDE00"
println("" + text.length + " " + text.charAt(0) + " " + text.charAt(9))
```

With `-Zbare-string` this prints `2 Some(a) None`. Without it the members are
called instead, giving `3`, `a` and an exception. A member which has no
extension method is an error under the flag, which says where it went:

```
-- Error: direct.scala:1:40 ----------------------------------------------------
1 |def middle(text: String): String = text.substring(1, 2)
  |                                   ^^^^^^^^^^^^^^
  |               substring is a member of String, which -Zbare-string hides;
  |               call scala.Primitive.substring instead
```

An interpolated string is an error in the same way, until an extension method
of `StringContext` gives it a meaning:

```
-- Error: anything.scala:1:38 --------------------------------------------------
1 |def describe(value: Object): String = s"value: $value"
  |                                      ^^^^^^^^^^^^^^^^
  |         s is an interpolator of StringContext, which -Zbare-string hides;
  |         call scala.Primitive.s instead
```

## The solution

`-Zbare-any` already drops the universal members from the alternatives of a
selection, before the typer decides whether it found anything; if none is
left, typing carries on to extension methods as for any name which is not a
member. This patch adds a second set to the same filter. `Definitions` says
what is in it:

```scala
def isHiddenString(sym: Symbol)(using Context): Boolean =
  sym.maybeOwner == StringClass
  && sym.is(Method)
  && !sym.isConstructor
  && sym != String_+
  && sym.name != nme.equals_
  && sym.name != nme.hashCode_
  && sym.name != nme.toString_
```

The set is every method the class declares, and not a list of names, because
the class is read from the JDK the compiler runs on, and each JDK adds to it:
a list would hide `strip` and let the next release's addition through.
`String` is final and overrides whatever it inherits from `CharSequence` and
`Comparable`, so there is no override elsewhere to think of. The exceptions
are the constructors; `+`, which the compiler defines; and `equals`,
`hashCode` and `toString`, which are universal members, and which `-Zbare-any`
and [`-Zbare-equality`](../bareany-equality/bareany-equality.md) hide.

`Typer.withoutHiddenUniversals` applies it, with the other two:

```scala
denot.filterWithPredicate: alt =>
  !(universals && defn.isHiddenUniversal(alt.symbol))
  && !(equality && defn.isHiddenEquality(alt.symbol))
  && !(string && (defn.isHiddenString(alt.symbol) || defn.isHiddenInterpolator(alt.symbol)))
```

`isHiddenInterpolator` holds for the members `s`, `raw` and `f` of
`StringContext`, which includes the object `s` whose `unapplySeq` a pattern
`case s"$key=$value"` calls. `s"..."` is typed as the selection
`StringContext("...").s`, so nothing more is needed for the literal to mean
an extension method of that name, which may take arguments of a narrower type
than `Any`, or be a macro. The other members of `StringContext` (`parts`,
and what a case class has) stay.

Hiding `charAt` would achieve little while `text(0)` compiled, so the two
conversions of `Predef` which stand in for the members, `augmentString` (to
`StringOps`) and `wrapString` (to a `Seq[Char]`), are not candidates in a
search for a view under the flag, in `Implicits`:

```scala
if !argument.isEmpty && config.Proscala.enabled(config.Proscala.BareString) && hidesUniversals then
  preEligible = preEligible.filterConserve: candidate =>
    !defn.hiddenStringViews.contains(candidate.implicitRef.underlyingRef.symbol)
```

That takes `stripMargin`, `toInt`, `map` and the rest of `StringOps` with
it. Any other conversion from `String` is tried as before, and may provide a
member of a hidden name. `RefChecks` no longer warns that an extension method
of such a name can never be selected.

As under `-Zbare-any`, three kinds of code still see the members: Java
sources, methods which the compiler writes, and code being inlined, which was
typed where it was written. `scala.Primitive` relies on the last. It is
compiled without the flag, and has an `inline def` for each method which
`String` has in Java 17, with every parameter `inline` so that the argument
is the receiver itself:

```scala
inline def charAt(inline value: String, inline index: Int): Char = value.charAt(index)
```

`Primitive.s`, `Primitive.raw` and `Primitive.f` take the `StringContext` and
its arguments. The compiler knows an interpolator by its symbol, to check the
format of `f` and to make a concatenation of `s`, and it does so before it
inlines; so `Inlines` puts `context.s(arguments*)` in the place of a call of
`Primitive.s`, as it does for `Universal.cast`, and the three make the code
which the literal made.

What is not hidden:

- **The static methods**, `String.valueOf` and `String.format`, which are
  members of the companion.
- **Members of a supertype.** A `String` which is passed as a `CharSequence`
  has that type's `length` and `charAt`.
- **Implicit `toString`** by `"" + value`, as `+` is the compiler's own.
- **Interpolators of other names**, which are extension methods already.
- **Code compiled without the flag.** There the members win, so an extension
  method of a member's name means one thing to a module compiled with the
  flag and another to one compiled without it. A library which defines such
  methods needs its users to compile with the flag as well.

The flag changes which programs are accepted, and which method a selection
on a `String` calls; nothing about what is pickled differs but for that call,
so code compiled with it and without it links freely.
