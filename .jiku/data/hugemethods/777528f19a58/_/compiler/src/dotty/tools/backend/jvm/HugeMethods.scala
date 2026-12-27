package dotty.tools.backend.jvm

import java.io.{ByteArrayInputStream, DataInputStream}

import scala.jdk.CollectionConverters.*

import dotty.tools.dotc.core.Contexts.*
import dotty.tools.dotc.core.Decorators.em
import dotty.tools.dotc.report
import dotty.tools.dotc.util.SourcePosition

/** The methods which HotSpot will never compile, for `-Zhuge-methods`.
 *
 *  HotSpot does not compile a method whose bytecode is longer than `HugeMethodLimit`, 8000
 *  bytes, while `DontCompileHugeMethods` is set, as it is unless a JVM is started with
 *  `-XX:-DontCompileHugeMethods`. The limit itself can be changed only in a debug build of the
 *  JVM. Such a method is interpreted every time it is called, and nothing says so.
 *
 *  The length is that of the `code` array of the method's `Code` attribute. It is known only
 *  once the class is written, since it depends on the width of each jump and on where each
 *  constant fell in the constant pool, so it is read back out of the class file.
 */
object HugeMethods:

  /** HotSpot's `HugeMethodLimit`. */
  final val Limit = 8000

  /** A method which is over the limit: the class it is in, by its internal name, its name and
   *  descriptor, the length of its bytecode, and where to say so.
   */
  final class Found(val className: String, val name: String, val descriptor: String, val size: Int,
      val pos: SourcePosition)

  /** The methods of a class file which are over the limit. A static initializer is not one of
   *  them, nor is the constructor of a static module: each runs once. The position of each is
   *  the one its class node has for it, or `classPos`.
   */
  def find(classfile: Array[Byte], classNode: AnyRef, classPos: SourcePosition): List[Found] =
    val (positions, isStaticModule) = classNode match
      case classNode: ClassNode1 => (classNode.methodPositions, classNode.isStaticModule)
      case _ => (java.util.Collections.emptyMap[String, SourcePosition](), false)
    val (className, sizes) = codeSizes(classfile)
    for
      (name, descriptor, size) <- sizes
      if size > Limit && name != "<clinit>" && !(isStaticModule && name == "<init>")
    yield
      val pos = positions.get(name + descriptor) match
        case null => classPos
        case pos => if pos.exists then pos.focus else classPos
      Found(className, name, descriptor, size, pos)

  /** Warns of each method found, in the order of the source: the classes are written in no
   *  particular one.
   */
  def warn(found: java.util.Collection[Found])(using Context): Unit =
    def order(method: Found) =
      val start = if method.pos.exists then method.pos.start else -1
      (method.pos.source.path, start, method.className, method.name, method.descriptor)
    for method <- found.asScala.toList.sortBy(order) do
      val owner = method.className.replace('/', '.')
      val what = if method.name == "<init>" then s"the constructor of $owner" else s"method ${method.name} of $owner"
      report.warning(
        em"""The bytecode of $what is ${method.size} bytes long.
            |HotSpot does not compile a method of more than $Limit bytes, so this one will only ever be interpreted.""",
        method.pos)

  /** The internal name of the class in a class file, and the name, descriptor and length of
   *  bytecode of each of its methods which has any.
   */
  def codeSizes(classfile: Array[Byte]): (String, List[(String, String, Int)]) =
    val in = DataInputStream(ByteArrayInputStream(classfile))
    in.skipBytes(8) // the magic number and the version
    val count = in.readUnsignedShort()
    val strings = Array.fill(count)("")
    val classes = new Array[Int](count)
    var index = 1
    while index < count do
      in.readUnsignedByte() match
        case 1 => strings(index) = in.readUTF()                // Utf8
        case 7 => classes(index) = in.readUnsignedShort()      // Class: the index of its name
        case 8 | 16 | 19 | 20 => in.skipBytes(2)               // String, MethodType, Module, Package
        case 15 => in.skipBytes(3)                             // MethodHandle
        case 5 | 6 => in.skipBytes(8); index += 1              // Long and Double take two entries
        case _ => in.skipBytes(4)                              // Integer, Float, the references, NameAndType, the dynamics
      index += 1
    in.skipBytes(2) // the access flags
    val className = strings(classes(in.readUnsignedShort()))
    in.skipBytes(2) // the superclass
    in.skipBytes(2 * in.readUnsignedShort()) // the interfaces
    val sizes = List.newBuilder[(String, String, Int)]
    def members(methods: Boolean): Unit =
      for _ <- 0 until in.readUnsignedShort() do
        in.skipBytes(2)
        val name = strings(in.readUnsignedShort())
        val descriptor = strings(in.readUnsignedShort())
        for _ <- 0 until in.readUnsignedShort() do
          val attribute = strings(in.readUnsignedShort())
          val length = in.readInt()
          if methods && attribute == "Code" then
            in.skipBytes(4) // the sizes of the stack and of the locals
            sizes += ((name, descriptor, in.readInt()))
            in.skipBytes(length - 8)
          else in.skipBytes(length)
    members(methods = false)
    members(methods = true)
    (className, sizes.result())
