# Warn of a method too long for HotSpot to compile

Under `-Zhuge-methods`, the JVM back end warns of each method it writes whose bytecode is longer than the 8,000 bytes beyond which HotSpot never compiles a method.

## Context

HotSpot starts by interpreting a method, and compiles it to machine code once
it has run often enough. It makes one exception which has nothing to do with
how often the method runs: a method of more than 8,000 bytes of bytecode is
never compiled.

```
product(bool, DontCompileHugeMethods, true, "Do not compile methods > HugeMethodLimit")
develop(intx, HugeMethodLimit,        8000, "Don't compile methods larger than this if +DontCompileHugeMethods")
```

Such a method is correct, and interpreted every time it is called. Nothing
reports it: not the compiler, not the JVM, not a test.

In Java a method of that length is a method somebody wrote, and it looks long.
In Scala it need not be. An `inline` method is expanded at each call, and a
macro writes whatever it writes, so the length of a method is that of what is
expanded in it. Soundness is made of both. Of the 291,000 methods in its
libraries' class files in December 2026, 22 were over the limit, initializers
which run once apart: among them the tree builder of an HTML parser, a
generated JSON decoder and a test framework's encoder, none of them long as
written.

## How to reproduce it

[`repro/`](repro/README.md) has a class whose methods add to a total through
an inline method:

```scala
inline def many(inline n: Long): Unit = …   // 128 additions

def huge(): Long =
  many(0); many(128); many(256); many(384); many(512); many(640); many(768); many(896)
  total

def split(): Long =
  small(); small(); small(); small(); small(); small(); small(); small()
  total
```

`huge` is 12,289 bytes. Called 20,000 times, after as many calls to warm it
up, it takes 450ms; started with `-XX:-DontCompileHugeMethods` the same JVM
takes 28ms, and `-XX:+PrintCompilation` never lists it. `split` makes the same
additions in eight calls of a method of 1,500 bytes, and is compiled.

## The feature

```
$ scalac -Zhuge-methods Sums.scala
-- Warning: Sums.scala:24:6
24 |  def huge(): Long =
   |      ^
   |The bytecode of method huge of Sums is 12289 bytes long.
   |HotSpot does not compile a method of more than 8000 bytes, so this one will only ever be interpreted.
```

Knowing which method it is is usually enough to put it right, by moving part
of an inlined body into an ordinary method.

- **The length is exact.** It is that of the `code` array of the method's
  `Code` attribute, which is what HotSpot compares with its limit. It is known
  only when the class is written, since it depends on the width of every jump
  and on where each constant fell in the constant pool, so it is read back out
  of the class file.
- **The method is named as the JVM has it**, which is how a profiler or
  `-XX:+PrintCompilation` names it: the body of a lambda is
  `$anonfun$render$1`, reported where the lambda is written, and a constructor
  is reported at its class.
- **Code which runs once is left out**: a static initializer, which is where
  the body of a top-level `object` goes, and the constructor of a static
  module. A method which is long and cold is reported all the same; the
  compiler cannot tell.
- **It is an ordinary warning**: an error under `-Werror`, silenced on a
  method by `@nowarn`, or everywhere by `-Wconf:msg=HotSpot does not compile:s`.
- **The limit is not an option.** `HugeMethodLimit` is a `develop` flag: a
  constant in every JVM which is not a debug build. Scala.js and Scala Native
  have no such limit, and nothing is reported for them.

The flag changes nothing the compiler writes: class files are the same, byte
for byte, with it and without.

## The change

The back end measures after the class is serialized, and reads the lengths
with a reader of its own (`backend/jvm/HugeMethods.scala`), which walks the
constant pool and the methods' attributes and needs nothing of ASM:

```scala
if methods && attribute == "Code" then
  in.skipBytes(4) // the sizes of the stack and of the locals
  sizes += ((name, descriptor, in.readInt()))
```

By then the trees and symbols are gone, and on current upstream the class is
written on another thread, with no `Context`. So where a method node is made,
and only under the flag, its source position is put in a table on its class
node (`ClassNode1.methodPositions`), by name and descriptor. What is found is
kept until every class is written, and reported from the main thread in the
order of the source. The back end of 3.10.1 is the same in that. On the 3.9
line and in 3.10.0 it has a `Context` where it writes a class, and reports
there.

## Not done

A method which is over the limit because of one expansion is not told which
one, and nothing is split automatically.
