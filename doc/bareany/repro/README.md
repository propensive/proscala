# Reproduction: `wait` and `notify` as a type's own names

`record.scala` uses the names of `AnyRef`'s monitor members for other things:
a `Dynamic` record with fields called `notify` and `wait`, an extension method
`notify` on an unrelated type, and a top-level method `notifyAll` called from
inside a class. `gate.scala` is a real monitor, written with `scala.Universal`.
`monitor.scala` calls `lock.wait()` directly, and `equality.scala` calls a case
class's `equals` and `getClass`.

## To reproduce

    scalac -Zbare-any -d out record.scala
    scala -cp out Test

prints

    daily; an hour; ding: supper; told 3

and

    scalac -Zbare-any -experimental -d out gate.scala
    scala -cp out Gates

prints `passed`: `Universal.wait(this)` and `Universal.notifyAll(this)` are
inlined to `this.wait()` and `this.notifyAll()`. (`scala.Universal` is
`@experimental`, hence the flag.)

With the flag, `monitor.scala` is rejected:

    wait is a universal member of AnyRef, which -Zbare-any hides;
    call scala.Universal.wait instead

and so is `equality.scala`:

    equals is a universal member of Any, which -Zbare-any hides;
    use == instead, or call scala.Universal.equals
    getClass is a universal member of Any, which -Zbare-any hides;
    call scala.Universal.getClass instead

and `text.scala`, which compares two points with `eq` and calls `toString`:

    toString is a universal member of Any, which -Zbare-any hides;
    call scala.Universal.toString instead

and `cast.scala`, which casts a value with `asInstanceOf`:

    asInstanceOf is a universal member of Any, which -Zbare-any hides;
    call scala.Universal.cast instead

and so is `final.scala`, which overrides `toString` and `clone`:

    toString is a universal member of Any, which -Zbare-any makes final;
    it cannot be overridden

Without `-Zbare-any`, as upstream has it, `monitor.scala`, `equality.scala`,
`text.scala`, `cast.scala` and `final.scala` compile, and
`record.scala` does not, because each name finds the member of `Object`:

    too many arguments for method notifyAll in class Object: (): Unit
    method notify in class Object must be called with () argument
    too many arguments for method notify in class Object: (): Unit
