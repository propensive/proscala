# Hide the universal members of `Any` and `AnyRef`, and forbid overriding them

Stops source code from finding `toString`, `equals`, `getClass`, `asInstanceOf`, `eq`, `ne`, `synchronized`, `wait`, `notify`, `notifyAll`, `clone` and `finalize` as members of every type, leaving their names free for a type's own vocabulary, with `scala.Universal` as the explicit way to call them; and treats `toString`, `clone` and `finalize` as final.

Enabled by `-Zbare-any` ([zflags](../zflags/zflags.md)); without it, upstream's code runs at every site this patch touches. `scala.Universal` ships in the supplementary `proscala-library` jar, not in `scala3-library`; see [compatibility.md](../compatibility.md).

## Context

Every class extends `java.lang.Object`, and so every reference has that
class's methods, whatever the type is for:

```scala
case class Invoice(total: Int)

def settle(invoice: Invoice) =
  invoice.wait()        // compiles: blocks until another thread notifies the invoice
  invoice.notify()      // compiles
```

Few types are monitors, yet all of them offer a monitor's interface, and
because a member always takes precedence, nothing else can use those names:
not an extension method `notify`, nor a `Dynamic` field called `wait`.

Soundness meets this where it gives typed access to data: a record with a
`notify` field cannot be read as `record.notify`, because the selection finds
`Object.notify`. Meanwhile the members are almost unused: across Soundness's
149 modules, `wait` and `notifyAll` were called in two files and `equals` in
three.

This is a step towards making `Any` and `AnyRef` *bare* — types with no
members that a value's own type did not choose. Only equality (`==`, `!=`),
hashing (`hashCode`, `##`) and the type tests remain, until equality has
something else to be defined by; and so that no class is written around the
hidden members, the ones which can be overridden no longer may be.

## How to reproduce

`record.scala` gives a `Dynamic` record the fields `notify` and `wait`, and
an unrelated type an extension method `notify`:

```scala
class Record(fields: Map[String, String]) extends Dynamic:
  def selectDynamic(name: String): String = fields(name)

extension (bell: Bell) def notify(message: String): String = s"ding: $message"

val wait: String = record.wait        // method wait in class Object must be called with () argument
bell.notify("supper")                 // too many arguments for method notify in class Object
```

With `-Zbare-any` both compile. The members are then reached through
`scala.Universal`, as `Universal.wait(lock)` or `Universal.getClass(value)`,
and a direct call is an error which says so:

```
-- Error: monitor.scala:4:7 ----------------------------------------------------
4 |  lock.wait()
  |  ^^^^^^^^^
  |  wait is a universal member of AnyRef, which -Zbare-any hides;
  |  call scala.Universal.wait instead
```

## The solution

The members cannot be removed: the compiler's own phases, the backends,
compiled libraries and every Java class that overrides one need the symbols.
So they stay, and only *finding* them from source changes. `Definitions`
names the hidden set:

```scala
@tu lazy val hiddenUniversalMethods: Set[Symbol] = Set(
  Object_wait, Object_waitL, Object_waitLI, Object_notify, Object_notifyAll,
  Object_finalize, Object_clone, Any_getClass, Any_equals, Any_toString,
  Object_eq, Object_ne, Object_synchronized, Any_asInstanceOf)
```

A selection already discards the alternatives it may not access before
deciding whether it found anything. The patch discards the hidden ones at the
same point, in `Typer.typedSelectWithAdapt`:

```scala
def tryType(tree: untpd.Select, qual: Tree, rawType: Type) =
  val checkedType = unhiddenType(accessibleType(rawType, superAccess), superAccess)
```

If nothing is left, typing carries on as for any name which is not a member:
to extension methods, then `Dynamic` and `Selectable`. For a bare identifier,
`findRef` drops the hidden alternatives in the same way.

Three kinds of code still see the members:

- **A selection from `super`.** A class may call what it inherits:
  `super.clone()`, or `super.equals(that)` in its own `equals`.
- **Java sources.**
- **Code being inlined.** It was typed where it was written, and its
  references are already resolved. This is all `scala.Universal` relies on: it
  is compiled without the flag, and each method is an `inline def`,

  ```scala
  inline def wait(value: AnyRef): Unit = value.wait()
  ```

  so its expansion in a `-Zbare-any` compilation is a call that no longer has
  to be found.

Only the exact symbols are hidden, with one exception. A member which
overrides one is that type's own choice, and is selected as usual:
`array.clone()`, `bitSet.clone()`. `clone` and `finalize` are `protected`, so
`Universal` has no method for them.

A cast is `Universal.cast[T](value)`, the one member which `Universal` has
under another name, and the one which is not left to be inlined. The compiler
puts `value.asInstanceOf[T]` in place of the call as soon as it is typed, with
the type argument as it was written, in `Inlines.inlineCall`:

```scala
if defn.isUniversalCast(symbol0) then
  tree0 match
    case Apply(TypeApply(_, targ :: Nil), arg :: Nil) =>
      return arg.select(defn.Any_asInstanceOf).appliedToTypeTree(targ).withSpan(tree0.span)
```

An inlined body would not be the same cast. Its type argument would be a type
put in the place of `T`, and capture checking takes a type which was written
as it stands, but infers the capture sets of one which was not: a cast to
`Array[Byte]` was checked differently through an inlined wrapper. And a macro
which is given the call as an argument, before anything is inlined, would see
a method call where it looks for a cast. For the same reason every parameter
of `Universal`'s other methods is `inline`: the argument is then the receiver
itself, where a value passed to a method may not be a fresh capability.

Only the cast written in source is hidden: a pattern `case text: String`, and
the casts the compiler writes for it, are as before, and so is `isInstanceOf`.

The exceptions are `equals` and `toString`, which are hidden with their
overrides, on every type: hiding only `Any`'s would make a case class's own
`equals` or `toString` an error in its source file, where the synthesised
method does not exist yet, and legal elsewhere. An override is known by its
name and its parameters, so an overload `equals(that: Version)` and Java's
static `Arrays.equals` and `Integer.toString(n)` are untouched. `Predef`'s
`eq` and `ne` for a nullable reference are hidden with the members they would
otherwise stand in for, and a method the compiler writes before typing it, as
it does an enumeration's `fromOrdinal`, is typed as before.

Overriding is checked later, in `RefChecks`, where every symbol knows what
it overrides. A method written in source which overrides `toString`, `clone`
or `finalize` is an error, as if those were `final`:

```
-- Error: final.scala:2:15 -----------------------------------------------------
2 |  override def toString: String = name
  |               ^
  |  toString is a universal member of Any, which -Zbare-any makes final;
  |  it cannot be overridden
```

The methods the compiler writes itself, as it does a case class's `toString`,
are not source, and an overload is not an override. `equals` and `hashCode`
may still be overridden, as under this flag alone equality has nothing else to
be defined by: [`-Zbare-equality`](../bareany-equality/bareany-equality.md)
gives it an extension method, and forbids overriding those two as well.

One case is not freed yet: a member which a *refinement* declares, as in
`Record { def notify: String }`, is still an error under the flag. A refined
type gives its member's type to the symbol its parent already has, which is
the hidden one. Soundness's schema-derived records are of this kind.

The flag changes which programs are accepted and nothing about the code
generated for them, so code compiled with it and without it links freely.
