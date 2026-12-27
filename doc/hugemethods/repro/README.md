# Reproduction: hugemethods

`Sums.scala` has four methods which add to a total through an inline method.
`small` makes 128 additions, and is about 1,500 bytes of bytecode; `huge` and
`quiet` make 1,024 each, about 12,000 bytes; `split` calls `small` eight times.
None is more than three lines of source.

```
scalac -Zhuge-methods -d . Sums.scala Timing.scala
```

With the flag:

```
-- Warning: Sums.scala:24:6
24 |  def huge(): Long =
   |      ^
   |The bytecode of method huge of Sums is 12289 bytes long.
   |HotSpot does not compile a method of more than 8000 bytes, so this one will only ever be interpreted.
1 warning found
```

`quiet` is as long, and is marked `@nowarn`. `Table`, whose body is as long
again, is an object: its body is a static initializer, which runs once, and is
not reported. Without the flag nothing is reported, and the class files are
the same either way.

`Timing` shows what the warning is about. It calls `huge` 20,000 times, and
then `split`, which makes the same additions:

```
$ java -cp .:scala-library.jar Timing
huge: 450ms
split: 0ms
$ java -XX:-DontCompileHugeMethods -cp .:scala-library.jar Timing
huge: 28ms
split: 0ms
$ java -XX:+PrintCompilation -cp .:scala-library.jar Timing | grep -o 'Sums::[a-z]*' | sort -u
Sums::small
Sums::split
Sums::total
```

(OpenJDK 25, on the machine the patch was written on.) `huge` is never
compiled, and is some sixteen times slower than it is when HotSpot is told to
compile it regardless; `split`, compiled, is folded to almost nothing.

`test.sh` checks the warning, not the timings.
