# Reproduction: tastyplugin

`Marker.scala` is a compiler plugin of one phase, which runs after `posttyper`
and before `pickler` and prints the name of each method it is given.
`Thing.scala` is a class of one method. It is compiled, and then compiled
again from the TASTy the first compilation left, with the plugin:

```
scalac -d plugin Marker.scala
cp plugin.properties plugin/ && (cd plugin && jar cf ../marker.jar .)
scalac -d classes Thing.scala
scalac -from-tasty -Xplugin:marker.jar -d out -classpath classes classes/pkg/Thing.tasty
```

Without the patch the last command fails as it starts, before it has compiled
anything:

```
Exception in thread "main" java.util.NoSuchElementException: key not found: posttyper
	...
	at dotty.tools.dotc.plugins.Plugins$.schedule(Plugins.scala:186)
	at dotty.tools.dotc.plugins.Plugins.addPluginPhases(Plugins.scala:127)
	at dotty.tools.dotc.Run.compileUnits(Run.scala:494)
	at dotty.tools.dotc.fromtasty.TASTYRun.compile(TASTYRun.scala:13)
```

With the patch the plugin's phase is given the class, and `out/pkg/Thing.class`
is written:

```
marker: <init>
marker: reverse
```

The same holds for the Scala Native plugin, which is what the patch was written
for: with `-Xplugin:nscplugin.jar` and the Scala Native libraries on the
classpath, `out/pkg/` holds `Thing.nir` beside the class file.
