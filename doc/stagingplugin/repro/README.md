# Reproduction: stagingplugin

`Marker.scala` is a compiler plugin of one phase, which runs after `posttyper`
and before `pickler` and prints the name of each method it is given.
`Staged.scala` stages a quote, `'{ (text: String) => text.reverse }`, with
whatever compiler settings it is passed, and applies the result to `"abc"`.

```
scalac -d plugin Marker.scala
cp plugin.properties plugin/ && (cd plugin && jar cf ../marker.jar .)
scalac -d . Staged.scala
java -cp .:<compiler and staging jars> Staged out -Xplugin:marker.jar -classpath <scala-library.jar>:<scala3-library.jar>
```

Without the patch the staging compiler fails as it starts, before it has
compiled anything:

```
Exception in thread "main" java.util.NoSuchElementException: key not found: posttyper
	...
	at dotty.tools.dotc.plugins.Plugins$.schedule(Plugins.scala:192)
```

With the patch the plugin's phase is given the class made for the quote, and
the quote runs:

```
marker: <init>
marker: $anonfun
marker: apply
cba
```

The same holds for the Scala Native plugin, which is what the patch was written
for: with `-Xplugin:nscplugin.jar` and the Scala Native libraries on the
classpath, `out/` holds `Generated$Code$From$Quoted.nir` beside the class file.
