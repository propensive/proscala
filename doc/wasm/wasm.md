# WIT / WebAssembly Component Model support

Vendors scala-wasm's WIT (WebAssembly Interface Types) support into the Scala.js backend, so Scala code can be compiled into WASM components that import and export typed WIT interfaces.

## Context

WebAssembly on its own only understands numbers: a `.wasm` module's imports and exports are functions over `i32`/`i64`/`f32`/`f64`. The **Component Model** is the layer above that which makes WASM modules composable: a *component* declares its interface in **WIT** (WebAssembly Interface Types), a small IDL with records, variants, flags, resources (handles to host objects), strings, lists, results and so on. Tooling then generates the "canonical ABI" glue that lifts and lowers these rich types across the component boundary, so a component written in Scala can call one written in Rust, or implement a WASI interface such as `wasi:cli/run`, without either side knowing about the other's runtime.

Scala.js 1.17+ has an experimental WasmBackend that compiles Scala.js IR directly to WebAssembly (rather than JavaScript), but upstream it still targets the JS embedding. The **scala-wasm** project extends that backend to emit standalone WASM *components* — which requires the compiler to know which Scala definitions correspond to WIT imports, exports and data types. The `wasm` patch vendors that support onto the Proscala compiler as a single patch: the backend/codegen changes and the `scala.scalajs.wit` user-facing library in `library-js`, plus a fix for a `ScopedVar` crash when generating WIT member defs at class scope. The build-side pieces are not in the patch — they live on `main`, like the rest of the build: the WIT-extended Scala.js IR (v1.22.0-wasm.4) is vendored at `mk/scalajs-ir/wasm/` and dropped into `compiler/src-scalajs-ir` by `bin/proscala-overlay`, and the switch of the sjs stdlib to the `io.github.scala-wasm` runtime is made by the Makefile, both applied automatically to any tree carrying the WIT sources.

The patch also carries the Scala.js stdlib's link-time Wasm guards on upstreams that predate them. `scala.collection.mutable.ArrayBuilder.make`, `Buffer` and `IndexedBuffer` each have a JS implementation (`js.WrappedArray`, a JS array behind `makeForJS`) and a Wasm one (`ArrayBuffer`); upstream [scala/scala3@72d15f5d8d](https://github.com/scala/scala3/commit/72d15f5d8d7b016ff7b073332a731c8611e2373a) made that choice with `linkTimeIf(LinkingInfo.isWebAssembly)`, which the linker resolves before reachability analysis, so a Wasm-only component never sees the JS branch. On an upstream without that commit the choice is a plain `if`, and linking a Wasm-only component against the resulting scalalib fails with `Uses JS interop with a Wasm-only module kind`. Each version of the patch includes those guards where its upstream lacks them, so the shipped `scalajs-scalalib_2.13.jar` links as a Wasm-only module on every Proscala target.

From upstream [#27630](https://github.com/scala/scala3/pull/27630) on, `main` builds its back-end against Scala.js 1.23.0, whose IR renames `jsNativeMembers` to `topLevelImportDefs` and adds nodes for Scala.js's own `@WasmImport` and `@WasmExport`. scala-wasm has no release on 1.23, and its linker reads only the IR of its own version, so on those upstreams the patch also takes that back out: `JSCodeGen` emits the 1.22 IR again, `PrepWasmInterop.scala` and the `scala.scalajs.wasm` definitions are removed, and two link-time tests in `library-js` name what scala-wasm has (`isWebAssembly` in `Symbol.scala`, `ModuleKind.MinimalWasmModule` in `ExecutionContext.scala`) in place of 1.23's `ModuleKind.WasmModule`. So `@WasmImport` and `@WasmExport` are not available on a Proscala build of such an upstream. That part of the patch goes once scala-wasm follows Scala.js 1.23.

## What the feature provides

A new `scala.scalajs.wit` package in the Scala.js standard library:

- **Annotations** (`scala.scalajs.wit.annotation`):
  - `@WitImport(module, name)` — a method whose body is `wit.native`, imported from another component (e.g. a WASI host function).
  - `@WitExport(module, name)` — a method exported from this component; declared on a `@WitExportInterface` trait and implemented in a `@WitImplementation` object.
  - `@WitRecord` — a final case class mapped to a WIT `record`.
  - `@WitVariant` — a sealed trait of case classes/objects mapped to a WIT `variant` (declaration order fixes the discriminant indices; each case carries at most one `value` field).
  - `@WitFlags(n)` — a final case class wrapping an `Int` bitset, mapped to WIT `flags`.
  - Resource annotations — `@WitResourceImport(module, name)` on a trait representing a host resource handle, with `@WitResourceConstructor`, `@WitResourceMethod`, `@WitResourceStaticMethod` and `@WitResourceDrop` on its members.
- **Types**: `Result[A, B]` with `Ok`/`Err` (WIT `result`), `Tuple2`–`TupleN` (WIT `tuple`), and `wit.unsigned.{UByte, UShort, UInt, ULong}` aliases for WIT's unsigned integer types.
- `wit.native`, the placeholder body for imported members (analogous to `js.native`).

## How it works

Conceptually, three layers:

1. **PrepJSInterop validation.** The Scala.js prep phase gains a `checkWitAnnotations` pass that validates every WIT-annotated definition early, with clear errors: `@WitRecord` must be a final class whose fields are Component-Model-compatible; `@WitVariant` must be a sealed trait/abstract class with at least one valid case; `@WitFlags` must wrap a single `Int value`; resource annotations must appear in the right context; and every parameter/result type of a `@WitImport`/`@WitExport` function is checked against a recursive `isComponentModelCompatible` predicate (primitives, `String`, unsigned aliases, `wit.Tuple*`, `wit.Result`, and WIT-annotated types).

2. **WitCodeGen.** A new `compiler/src/dotty/tools/backend/sjs/WitCodeGen.scala` (~470 lines), driven from `JSCodeGen`, detects WIT annotations during class generation and emits the WIT-specific IR: `WitNativeMemberDef` for imports and resource members (carrying module name, WIT function name and a `wit.FuncType` signature), `WitExportDef` wrapping the implementing `MethodDef` for exports, `WitFunctionApply` for calls to imported members, and `NativeWasmComponentResourceClass` class defs for `@WitResourceImport` traits. Its `toWIT` conversion maps Scala types to WIT `ValType`s (records, variants, flags, tuples, options, lists…) using pre-erasure type information.

3. **IR extensions.** The vendored Scala.js IR adds `WasmInterfaceTypes.scala` (the WIT type algebra) plus new tree nodes, tags, serializers and types, so the linker's WASM backend can later generate the component's canonical-ABI lifts/lowers and the `.wit` world from the emitted defs.

## Code

Exporting a WASI command entry point and importing a host function:

```scala
import scala.scalajs.wit
import scala.scalajs.wit.annotation.*
import scala.scalajs.wit.{Result, Ok}

object Host {
  @WitImport("example:host/utils@0.1.0", "log")
  def log(message: String): Unit = wit.native
}

@WitExportInterface
trait Run {
  @WitExport("wasi:cli/run@0.2.0", "run")
  def run(): Result[Unit, Unit]
}

@WitImplementation
object RunImpl extends Run {
  def run(): Result[Unit, Unit] = {
    Host.log("Hello from a Scala WASM component!")
    Ok(())
  }
}
```

Modelling WIT data types:

```scala
import scala.scalajs.wit.annotation.*

@WitRecord
final case class Point(x: Int, y: Int)

@WitVariant
sealed trait Status
object Status {
  case object Pending extends Status
  final case class Failed(value: String) extends Status
}
```
