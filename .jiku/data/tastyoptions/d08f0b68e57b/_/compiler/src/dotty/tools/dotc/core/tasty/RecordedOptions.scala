package dotty.tools.dotc
package core.tasty

import config.Proscala
import config.Settings.{Setting, SettingsState}
import core.Contexts.*
import core.Decorators.*
import DottyUnpickler.AttributesSectionUnpickler
import TastyUnpickler.{NameTable, SectionUnpickler}

import dotty.tools.io.{AbstractFile, FileExtension, JarArchive, Path}
import dotty.tools.tasty.{TastyBuffer, TastyReader}

/** The options a unit was compiled with which a recompilation from its TASTy
 *  needs, if it is to generate the code the original compilation did.
 *
 *  They are written to a section of their own, which is not one of upstream's:
 *
 *      Section "ProscalaOptions": Utf8Ref*
 *
 *  Each `Utf8Ref` is an option in the form it takes on the command line
 *  (`-experimental`, `-Xmax-inlines:64`), for each of `recordable` whose value
 *  is not its default, in that order. A reader finds a section by its name, so
 *  a compiler which does not know this one never looks at it. The section is
 *  written under `-Zrecorded-options` only, and then always, even when empty:
 *  a file with the section says that every option it does not name had its
 *  default, where a file without it says nothing.
 *
 *  A run from TASTy takes the options from the files it is given (`applyTo`),
 *  along with explicit nulls, which upstream records as an attribute.
 */
object RecordedOptions:

  final val SectionName = "ProscalaOptions"

  /** What a run is to do where the files it reads were compiled with different
   *  values of an option.
   */
  private enum Merge:
    /** The option changes the code generated for a unit, so no one value suits
     *  units compiled with different ones: an error.
     */
    case Agree
    /** The option only allows more (experimental definitions, deeper inlining),
     *  and a unit which compiled without it generates the same code with it: the
     *  most permissive value is taken.
     */
    case Widest

  /** The recorded options: those which a phase after the pickler consults, and
   *  which say how a source is compiled rather than what for or where. So not
   *  the platform, the Java version or the optimizer, which a recompilation may
   *  choose anew, nor any path. The order is the order they are written in.
   */
  private def recordable(using Context): List[(Setting[?], Merge)] =
    val settings = ctx.settings
    List(
      settings.YnoFlexibleTypes -> Merge.Agree,
      settings.YflexifyTasty -> Merge.Agree,
      settings.experimental -> Merge.Widest,
      settings.XmaxInlines -> Merge.Widest,
      settings.XmaxInlinedTrees -> Merge.Widest,
      settings.YcheckAllPatmat -> Merge.Agree,
      settings.YnoPatmatOpt -> Merge.Agree,
      settings.YlegacyLazyVals -> Merge.Agree,
      settings.XmixinForceForwarders -> Merge.Agree,
      settings.XnoForwarders -> Merge.Agree,
      settings.XnoGenericSig -> Merge.Agree,
      settings.Zfeature(Proscala.BareEquality) -> Merge.Agree,
      settings.Zfeature(Proscala.Deterministic) -> Merge.Agree,
      settings.Zfeature(Proscala.InlineSourceMaps) -> Merge.Agree,
    )

  /** The options to record for this compilation. */
  private def current(using Context): List[String] =
    for (setting, _) <- recordable if !setting.isDefault yield
      setting.value match
        case true => setting.name
        case value => s"${setting.name}:$value"

  /** Adds the section to `pickler`, if options are to be recorded. */
  def pickle(pickler: TastyPickler)(using Context): Unit =
    if Proscala.enabled(Proscala.RecordedOptions) then
      val buf = new TastyBuffer(16)
      pickler.newSection(SectionName, buf)
      for option <- current do buf.writeNat(pickler.nameBuffer.utf8Index(option).index)

  /** Reads the section: each option it holds. */
  def unpickle(reader: TastyReader, nameAtRef: NameTable): List[String] =
    val options = List.newBuilder[String]
    while !reader.isAtEnd do options += nameAtRef(reader.readNameRef().index).toString
    options.result()

  private object OptionsSectionUnpickler extends SectionUnpickler[List[String]](SectionName):
    def unpickle(reader: TastyReader, nameAtRef: NameTable): List[String] =
      RecordedOptions.unpickle(reader, nameAtRef)

  /** What a TASTy file says of the options it was compiled with: whether with
   *  explicit nulls, and the options it records, if it records any.
   */
  private case class Recorded(path: String, explicitNulls: Boolean, options: Option[List[String]])

  private def read(file: AbstractFile, path: String): Option[Recorded] =
    try
      val unpickler = new TastyUnpickler(file.toByteArray)
      val attributes = unpickler.unpickle(new AttributesSectionUnpickler).map(_.attributes)
      // A file without attributes, or one of a Java source, says nothing of how Scala is compiled
      attributes.filterNot(_.isJava).map: attributes =>
        Recorded(path, attributes.explicitNulls, unpickler.unpickle(OptionsSectionUnpickler))
    catch case scala.util.control.NonFatal(_) =>
      None // `ReadTasty` reports a file which cannot be read

  /** What each TASTy file among `files`, and in each jar among them, says. */
  private def recordedIn(files: List[AbstractFile])(using Context): List[Recorded] =
    val ignored = ctx.settings.YfromTastyIgnoreList.value.toSet
    def tastyIn(dir: AbstractFile): Iterator[AbstractFile] =
      dir.iterator.flatMap(file => if file.isDirectory then tastyIn(file) else Iterator(file).filter(_.ext.isTasty))
    files.flatMap: file =>
      file.ext match
        case FileExtension.Tasty => read(file, file.path)
        case FileExtension.Jar =>
          val jar = JarArchive.open(Path(file.path))
          try
            tastyIn(jar)
              .filterNot(entry => ignored(entry.path.stripPrefix("/").replace("/", java.io.File.separator)))
              .flatMap(entry => read(entry, s"${file.path}(${entry.path.stripPrefix("/")})")).toList
          finally jar.close()
        case _ => Nil

  /** The settings for a run which compiles `files` from TASTy: those of the
   *  context, and for each option that was not given on the command line, the
   *  value the files were compiled with. Reports an error where the files were
   *  compiled with different values of an option that changes generated code,
   *  since a run has one value of each for all its units.
   */
  def applyTo(files: List[AbstractFile])(using Context): SettingsState =
    val recorded = recordedIn(files)
    var state = ctx.settingsState.reinitializedCopy()

    def disagreement(option: String, values: Map[String, List[Recorded]]): Unit =
      val examples = values.toList.sortBy(_._1).map: (value, files) =>
        s"$value in ${files.head.path}"
      report.error(
        em"""The TASTy files were compiled with different values of $option: ${examples.mkString(", ")}.
            |A run has one value for all its files: recompile them in separate runs, or give $option explicitly.""")

    val explicitNulls = ctx.settings.YexplicitNulls
    if !explicitNulls.wasSetByUser then
      val values = recorded.groupBy(_.explicitNulls)
      if values.size > 1 then
        disagreement(explicitNulls.name, values.map((value, files) => (if value then "on" else "off", files)))
      else if values.contains(true) then state = explicitNulls.updateIn(state, true)

    // The value of each recordable setting in each file which records options
    val recording: List[(Recorded, SettingsState)] =
      val known = recordable.flatMap((setting, _) => setting.allFullNames).toSet
      val states = collection.mutable.HashMap[List[String], SettingsState]()
      for file <- recorded; options <- file.options yield
        file -> states.getOrElseUpdate(options, {
          val (understood, unknown) = options.partition(option => known(option.takeWhile(_ != ':')))
          for option <- unknown do
            report.warning(
              em"${file.path} records the option $option, which this compiler does not apply to a run from TASTy")
          val summary = ctx.settings.processArguments(understood, processAll = true)
          for error <- summary.errors do
            report.error(em"${file.path} records an option which cannot be applied: $error")
          summary.sstate
        })

    if recording.nonEmpty then
      for (setting, merge) <- recordable if !setting.wasSetByUser do
        val values = recording.groupMap((_, fileState) => setting.valueIn(fileState))((file, _) => file)
        if values.size == 1 then
          state = setting.updateIn(state, values.head._1)
        else merge match
          case Merge.Agree =>
            disagreement(setting.name, values.map((value, files) => (value.toString, files)))
          case Merge.Widest =>
            val widest = values.keys.reduce[Any]:
              case (a: Int, b: Int) => a.max(b)
              case (a: Boolean, b: Boolean) => a || b
              case (a, _) => a
            state = setting.updateIn(state, widest)

    state
  end applyTo

end RecordedOptions
