# ==============================================================================
# Simplified non-bootstrapped release build for the Scala 3 compiler.
#
# Reproduces the essential parts of the sbt build (project/Build.scala) using a
# downloaded reference `scalac` invoked as a one-off `java` process, plus `javac`
# and `jar`. Produces the standard-distribution JARs into release/lib.
#
# Single non-bootstrapped stage: everything is compiled with the already-published
# reference compiler ($(REF_VERSION)). Portable to GNU Make 3.81 (macOS default):
# argfiles/manifests are written with shell `printf`, not the 4.0+ `$(file ...)`.
# ==============================================================================

# ---- Versions (invariant across streams; per-stream values live in mk/<stream>.mk) -
SCALA2_VERSION     := 2.13.18
ASM_VERSION        := 9.9.0-scala-1
MTAGS_VERSION      := 1.6.7
LSP4J_VERSION      := 1.0.0
GSON_VERSION       := 2.11.0
JAVA_TARGET        := 17
# Scala Native: the version whose compiler plugin and standard library this
# build compiles from source, and whose runtime jars they are compiled against.
SN_VERSION         := 0.5.14

# ---- Directories -------------------------------------------------------------
# Build artefacts and the release tree are laid out per tree, under a name
# BRANCH. In a tree made by bin/proscala-tree (which writes .proscala-stream)
# that is the tree's directory name — worktrees/3.10 builds into release/3.10/
# and .build/3.10/; in any other checkout it is the git branch, falling back to
# the short commit. Override with `make BRANCH=<name>`.
# Downloaded Maven jars are shared (.build/jars): they are version-keyed and
# identical across branches, so there is no need to re-download them per branch.
ROOT     := $(patsubst %/,%,$(dir $(abspath $(lastword $(MAKEFILE_LIST)))))
STREAM_FILE := $(wildcard $(ROOT)/.proscala-stream)
ifneq ($(origin BRANCH),command line)
  ifneq ($(STREAM_FILE),)
    BRANCH := $(notdir $(ROOT))
  else
    BRANCH := $(shell git -C $(ROOT) symbolic-ref --quiet --short HEAD 2>/dev/null || git -C $(ROOT) rev-parse --short HEAD 2>/dev/null || echo detached)
  endif
endif
JARS     := $(ROOT)/.build/jars
BUILD    := $(ROOT)/.build/$(BRANCH)
CLASSES  := $(BUILD)/classes
GEN      := $(BUILD)/gen
RELEASE  := $(ROOT)/release/$(BRANCH)
LIB      := $(RELEASE)/lib
BIN      := $(RELEASE)/bin
# Third-party runtime jars live in their own dir, kept separate from the jars we
# build (release/<branch>/lib) so a published release can ship only our modules.
DEPS     := $(RELEASE)/deps

# ---- Per-stream configuration ------------------------------------------------
# The settings that differ between streams (versions, reference compiler, per-tree
# extra deps) live in mk/<stream>.mk; everything else here is shared and, where a
# tree genuinely differs, auto-detected (e.g. HAS_DIRECTIVES, WIT_SRC). STREAM is
# read from .proscala-stream, written by bin/proscala-tree; elsewhere pass it
# explicitly (make STREAM=3.10 ...).
ifneq ($(STREAM_FILE),)
  STREAM ?= $(strip $(shell cat $(STREAM_FILE)))
endif
STREAM ?= $(word 2,$(subst /, ,$(BRANCH)))
STREAM_MK := $(ROOT)/mk/$(STREAM).mk
ifeq ($(wildcard $(STREAM_MK)),)
  $(error Cannot determine stream from branch '$(BRANCH)'. Pass STREAM=3.9|3.10, \
    e.g. `make STREAM=3.10`. Looked for $(STREAM_MK).)
endif
include $(STREAM_MK)

# ---- ASM for the tree's own JVM backend --------------------------------------
# Streams up to 3.9 compile against the shaded org.scala-lang.modules:scala-asm;
# from 3.10 upstream imports org.objectweb.asm directly, so mk/3.10.mk overrides
# these with the org.ow2.asm jars. The reference compiler has the same split:
# up to 3.9.x it needs the shaded scala-asm on its classpath, from 3.10.0-RC1 the
# org.ow2.asm jars (REF_ASM_JARS, bare jar names under $(JARS); mk/3.10.mk
# overrides it too).
TREE_ASM_MAVEN_PATHS ?=
TREE_ASM_JARS ?= $(ASM_JAR)
TREE_ASM_COORDS ?= org.scala-lang.modules:scala-asm:$(ASM_VERSION)
REF_ASM_JARS ?= scala-asm-$(ASM_VERSION).jar

MC := https://repo1.maven.org/maven2
# Maven Central answers HTTP 429 to an address which asks for too much at once,
# as a CI runner's shared one does: each download is tried again, after the wait
# the server names (curl honours Retry-After), before the build gives up. Only
# what may pass is tried again (429, 5xx, a timeout): a jar which is not there
# fails at once.
CURL := curl -fsSL --retry 8 --retry-max-time 600

# Build-time constants
GITHASH := $(shell git rev-parse --short=7 HEAD 2>/dev/null || echo unknown)
YEAR    := $(shell date +%Y)
JAVAC_FLAGS := -Xlint:unchecked -Xlint:deprecation --release $(JAVA_TARGET)

# ---- Make helpers ------------------------------------------------------------
empty :=
space := $(empty) $(empty)
cpjoin = $(subst $(space),:,$(strip $1))

.DEFAULT_GOAL := release

# Build modules in parallel by default. Module outputs are isolated (per-module
# class/arg/manifest dirs and distinct jar names), so this is race-free. Override
# on the command line with e.g. `make -j1` or `make -j12`. ~6 is a sweet spot:
# scalac is already multi-threaded, so higher just oversubscribes cores.
MAKEFLAGS += -j6

# ---- scala.scalajs.wit support (WASM trees only) -----------------------------
# On trees that carry the Scala.js WIT API (library-js/.../scala/scalajs/wit),
# the published scalajs-library must carry that API too, so downstream code can
# compile `witImportCall` calls. Building it needs a Scala 2.13 + Scala.js
# toolchain (the scala-wasm scalajs-compiler), pulled in only when the wit
# sources are present. WIT_SRC is empty on non-WASM trees, disabling all of this.
WIT_SRC := $(wildcard library-js/src/scala/scalajs/wit/package.scala)

# The scalajs artifacts (and the vendored IR the overlay drops in) depend on
# whether this tree carries the WASM/WIT feature. A non-WASM tree uses its
# stream's stock Scala.js — BASE_SCALAJS_VERSION from mk/<stream>.mk, published
# under org/scala-js. A WASM tree (wit sources present) uses the scala-wasm fork
# (io/github/scala-wasm), whose IR and runtime the WASM backend requires.
ifeq ($(strip $(WIT_SRC)),)
  SCALAJS_VERSION := $(BASE_SCALAJS_VERSION)
  SCALAJS_GROUP   := org/scala-js
else
  SCALAJS_VERSION := 1.22.0-wasm.4
  SCALAJS_GROUP   := io/github/scala-wasm
endif

# ---- Scala Native --------------------------------------------------------------
# The build makes its own Scala Native compiler plugin and its own Scala Native
# standard library, for every tree (step 12d), and compiles tasty-core and
# proscala-library to NIR with them. Scala Native publishes both for released
# Scala versions only, and its plugin is built against one compiler's internals,
# so a published one cannot serve a snapshot of a branch — nor, reliably, the
# fork. What is downloaded is Scala Native's source at $(SN_VERSION), its
# runtime libraries (which do not depend on the Scala version), and its Scala
# 2.13 standard library, from which the Scala 3 one takes the specialised
# classes the Scala 3 compiler does not emit.
#
# Scala Native keeps its plugin's version-specific sources, and its patches to
# the standard library, by Scala version, and the build picks among them by
# SN_SCALA_VERSION: the tree's own version, unless the tree is an earlier Scala
# than its version says.
#
# lts-3.9 develops 3.9.1 by name, but is 3.9.0 and one commit: what will be
# 3.9.1 is on release-3.9.1, 1,393 commits on, with the compiler internals
# Scala Native's sources for 3.9.1 are written against. Until a 3.9 tree has
# them — a catch of several types kept for the backends (upstream #27294) is
# the one looked for — it takes Scala Native's sources for 3.9.0. This is here,
# and not in mk/3.9.mk, because a 3.9 tree is not always built with that
# config: a tree of lts-3.9 which is not the stream's has mk/target.mk, which
# bin/proscala-buildconf bases on mk/3.10.mk for its module layout.
ifneq ($(filter 3.9.%,$(VERSION)),)
ifeq ($(shell grep -l SimpleMultiCatch compiler/src/dotty/tools/dotc/transform/TryCatchPatterns.scala 2>/dev/null),)
  SN_SCALA_VERSION ?= 3.9.0
endif
endif
SN_SCALA_VERSION ?= $(VERSION)
SN_NATIVE_LIBS := javalib auxlib clib posixlib windowslib nativelib
SN_MAVEN_PATHS := \
  org/scala-native/scalalib_native0.5_2.13/$(SCALA2_VERSION)+$(SN_VERSION)/scalalib_native0.5_2.13-$(SCALA2_VERSION)+$(SN_VERSION).jar \
  $(foreach n,$(SN_NATIVE_LIBS),org/scala-native/$(n)_native0.5_3/$(SN_VERSION)/$(n)_native0.5_3-$(SN_VERSION).jar)
SN_SRC_URL := https://github.com/scala-native/scala-native/archive/refs/tags/v$(SN_VERSION).tar.gz
SN_SRC_TGZ := $(JARS)/scala-native-$(SN_VERSION).tar.gz

WIT_TOOLCHAIN_PATHS := $(if $(WIT_SRC), \
  org/scala-lang/scala-compiler/$(SCALA2_VERSION)/scala-compiler-$(SCALA2_VERSION).jar \
  org/scala-lang/scala-reflect/$(SCALA2_VERSION)/scala-reflect-$(SCALA2_VERSION).jar \
  org/scala-lang/scala-library/$(SCALA2_VERSION)/scala-library-$(SCALA2_VERSION).jar \
  io/github/scala-wasm/scalajs-compiler_$(SCALA2_VERSION)/$(SCALAJS_VERSION)/scalajs-compiler_$(SCALA2_VERSION)-$(SCALAJS_VERSION).jar)

# ==============================================================================
# Dependencies (downloaded from Maven Central, cached under .build/jars)
# ==============================================================================
MAVEN_PATHS := $(EXTRA_MAVEN_PATHS) $(WIT_TOOLCHAIN_PATHS) $(TREE_ASM_MAVEN_PATHS) $(SN_MAVEN_PATHS) \
  org/scala-lang/scala3-compiler_3/$(REF_VERSION)/scala3-compiler_3-$(REF_VERSION).jar \
  org/scala-lang/scala3-library_3/$(REF_VERSION)/scala3-library_3-$(REF_VERSION).jar \
  org/scala-lang/scala-library/$(REF_VERSION)/scala-library-$(REF_VERSION).jar \
  org/scala-lang/tasty-core_3/$(REF_VERSION)/tasty-core_3-$(REF_VERSION).jar \
  org/scala-lang/scala3-interfaces/$(REF_VERSION)/scala3-interfaces-$(REF_VERSION).jar \
  org/scala-lang/modules/scala-asm/$(ASM_VERSION)/scala-asm-$(ASM_VERSION).jar \
  org/scala-sbt/compiler-interface/$(COMPILER_IFACE_VER)/compiler-interface-$(COMPILER_IFACE_VER).jar \
  org/scala-sbt/util-interface/$(UTIL_IFACE_VER)/util-interface-$(UTIL_IFACE_VER).jar \
  org/jline/jline-reader/$(JLINE_VERSION)/jline-reader-$(JLINE_VERSION).jar \
  org/jline/jline-terminal/$(JLINE_VERSION)/jline-terminal-$(JLINE_VERSION).jar \
  org/jline/jline-terminal-jni/$(JLINE_VERSION)/jline-terminal-jni-$(JLINE_VERSION).jar \
  io/get-coursier/interface/$(COURSIER_IFACE_VER)/interface-$(COURSIER_IFACE_VER).jar \
  $(LZ4_GROUP)/lz4-java/$(LZ4_VERSION)/lz4-java-$(LZ4_VERSION).jar \
  $(SCALAJS_GROUP)/scalajs-scalalib_2.13/$(SCALA2_VERSION)+$(SCALAJS_VERSION)/scalajs-scalalib_2.13-$(SCALA2_VERSION)+$(SCALAJS_VERSION).jar \
  com/google/guava/guava/$(GUAVA_VERSION)/guava-$(GUAVA_VERSION).jar \
  com/google/guava/failureaccess/$(FAILUREACCESS_VER)/failureaccess-$(FAILUREACCESS_VER).jar \
  org/scalameta/mtags-interfaces/$(MTAGS_VERSION)/mtags-interfaces-$(MTAGS_VERSION).jar \
  org/scalameta/mtags-shared_$(SCALA2_VERSION)/$(MTAGS_VERSION)/mtags-shared_$(SCALA2_VERSION)-$(MTAGS_VERSION)-sources.jar \
  org/eclipse/lsp4j/org.eclipse.lsp4j/$(LSP4J_VERSION)/org.eclipse.lsp4j-$(LSP4J_VERSION).jar \
  org/eclipse/lsp4j/org.eclipse.lsp4j.jsonrpc/$(LSP4J_VERSION)/org.eclipse.lsp4j.jsonrpc-$(LSP4J_VERSION).jar \
  com/google/code/gson/gson/$(GSON_VERSION)/gson-$(GSON_VERSION).jar \
  $(SCALAJS_GROUP)/scalajs-library_2.13/$(SCALAJS_VERSION)/scalajs-library_2.13-$(SCALAJS_VERSION).jar \
  $(SCALAJS_GROUP)/scalajs-javalib/$(SCALAJS_VERSION)/scalajs-javalib-$(SCALAJS_VERSION).jar

# The stamp is named after the files it stands for, so that it says nothing of
# any other set: $(JARS) is shared by every build in a tree, and CI restores it
# from the cache of another target when a target has none of its own, stamp and
# all. (An overlaid Makefile has the time of its commit, so it is older than any
# stamp, and does not bring the download step about by itself.)
DEPS_STAMP := $(JARS)/.stamp-$(firstword $(shell printf '%s\n' '$(MAVEN_PATHS) $(SN_SRC_URL)' | cksum))

# Depends on the Makefile so a version bump re-runs the download step (only the
# newly-named, missing jars are actually fetched).
$(DEPS_STAMP): Makefile
	@mkdir -p $(JARS)
	@for p in $(MAVEN_PATHS); do \
	  f=$(JARS)/$$(basename $$p); \
	  if [ ! -f "$$f" ]; then \
	    echo "  download $$(basename $$p)"; \
	    $(CURL) "$(MC)/$$p" -o "$$f.part" && mv "$$f.part" "$$f" \
	      || { rm -f "$$f.part"; echo "FAILED: $(MC)/$$p" >&2; exit 1; }; \
	  fi; \
	done
	@if [ ! -f '$(SN_SRC_TGZ)' ]; then \
	  echo "  download $(notdir $(SN_SRC_TGZ))"; \
	  $(CURL) '$(SN_SRC_URL)' -o '$(SN_SRC_TGZ).part' && mv '$(SN_SRC_TGZ).part' '$(SN_SRC_TGZ)' \
	    || { echo "FAILED: $(SN_SRC_URL)" >&2; exit 1; }; \
	fi
	@touch $@

.PHONY: deps
deps: $(DEPS_STAMP)

# Every third-party jar is actually produced by the $(DEPS_STAMP) recipe above,
# but modules list individual jars as prerequisites. Give those jars an explicit
# rule with an order-only dependency on the stamp (the empty recipe leaves the
# downloaded file in place) so a parallel build (`-j`) blocks on the download
# step instead of racing it and failing with "No rule to make target ...jar".
$(JARS)/%.jar: | $(DEPS_STAMP)
	@:

# ---- Reference compiler classpath & launcher --------------------------------
REF_JARS := \
  scala3-compiler_3-$(REF_VERSION).jar \
  scala3-library_3-$(REF_VERSION).jar \
  scala-library-$(REF_VERSION).jar \
  tasty-core_3-$(REF_VERSION).jar \
  scala3-interfaces-$(REF_VERSION).jar \
  $(REF_ASM_JARS) \
  compiler-interface-$(COMPILER_IFACE_VER).jar \
  util-interface-$(UTIL_IFACE_VER).jar

REF_CP := $(call cpjoin,$(addprefix $(JARS)/,$(REF_JARS)))
REFC   := java -cp "$(REF_CP)" dotty.tools.dotc.Main

# ---- Third-party jar paths (reused across modules) ---------------------------
ASM_JAR            := $(JARS)/scala-asm-$(ASM_VERSION).jar
COMPILER_IFACE_JAR := $(JARS)/compiler-interface-$(COMPILER_IFACE_VER).jar
UTIL_IFACE_JAR     := $(JARS)/util-interface-$(UTIL_IFACE_VER).jar
COURSIER_IFACE_JAR := $(JARS)/interface-$(COURSIER_IFACE_VER).jar
JLINE_JARS         := $(JARS)/jline-reader-$(JLINE_VERSION).jar \
                      $(JARS)/jline-terminal-$(JLINE_VERSION).jar \
                      $(JARS)/jline-terminal-jni-$(JLINE_VERSION).jar
LZ4_JAR            := $(JARS)/lz4-java-$(LZ4_VERSION).jar
GUAVA_JARS         := $(JARS)/guava-$(GUAVA_VERSION).jar $(JARS)/failureaccess-$(FAILUREACCESS_VER).jar
MTAGS_IFACE_JAR    := $(JARS)/mtags-interfaces-$(MTAGS_VERSION).jar
MTAGS_SHARED_SRC   := $(JARS)/mtags-shared_$(SCALA2_VERSION)-$(MTAGS_VERSION)-sources.jar
LSP4J_JARS         := $(JARS)/org.eclipse.lsp4j-$(LSP4J_VERSION).jar \
                      $(JARS)/org.eclipse.lsp4j.jsonrpc-$(LSP4J_VERSION).jar \
                      $(JARS)/gson-$(GSON_VERSION).jar
SJS_LIBRARY_JAR    := $(JARS)/scalajs-library_2.13-$(SCALAJS_VERSION).jar
SJS_JAVALIB_JAR    := $(JARS)/scalajs-javalib-$(SCALAJS_VERSION).jar
# The Scala 2.13 standard library as Scala.js IR, for this Scala.js: the Scala 3
# one takes from it the classes the Scala 3 compiler does not emit (step 11)
SJS_SCALALIB_213   := $(JARS)/scalajs-scalalib_2.13-$(SCALA2_VERSION)+$(SCALAJS_VERSION).jar
# Scala Native: the runtime libraries, and the 2.13 standard library (see above)
SN_RUNTIME_JARS    := $(foreach n,$(SN_NATIVE_LIBS),$(JARS)/$(n)_native0.5_3-$(SN_VERSION).jar)
SN_SCALALIB_213    := $(JARS)/scalalib_native0.5_2.13-$(SCALA2_VERSION)+$(SN_VERSION).jar

.PHONY: check-ref
check-ref: deps
	$(REFC) -version

# ==============================================================================
# Shared scalac argfile (common options, written once via portable printf).
# Space-containing -Wconf flags are wrapped in double quotes so the compiler's
# @argfile tokenizer keeps them as single arguments.
# ==============================================================================
COMMON_ARGS := $(GEN)/common.args

$(COMMON_ARGS): Makefile
	@mkdir -p $(GEN)
	@printf '%s\n' \
	  -feature -deprecation -unchecked $(WERROR_FLAGS) \
	  -encoding UTF8 \
	  -language:implicitConversions \
	  --java-output-version:$(JAVA_TARGET) \
	  -Yexplicit-nulls -Wsafe-init \
	  '"-Wconf:msg=package scala contains object and package with same name:i"' \
	  '"-Wconf:src=scaladoc-testcases/.*:s"' \
	  '"-Wconf:msg=The RHS of reassignment must be transitively initialized:i"' \
	  '"-Wconf:msg=Could not verify that the method argument is transitively initialized:i"' \
	  '"-Wconf:msg=may cause initialization errors:i"' \
	  '"-Wconf:cat=deprecation&origin=scala\.collection\.Iterable\.stringPrefix:s"' \
	  > $@

# Canned recipe: compile a Scala module with a given compiler launcher.
#   $(1) = compiler launch command (e.g. $(REFC) or $(STAGEC))
#   $(2) = module key (subdir under $(CLASSES))
#   $(3) = -classpath value (may be empty)
#   $(4) = source roots to scan for *.scala / *.java
# Sources are sorted (LC_ALL=C) for a deterministic order — the non-bootstrapped
# stdlib self-compile is sensitive to source order.
define scalac_with
	@rm -rf $(CLASSES)/$(2) && mkdir -p $(CLASSES)/$(2)
	@cp $(COMMON_ARGS) $(CLASSES)/$(2).args
	$(if $(strip $(3)),@printf '%s\n' -classpath '$(3)' >> $(CLASSES)/$(2).args)
	@printf '%s\n' -d $(CLASSES)/$(2) >> $(CLASSES)/$(2).args
	@find $(4) \( -name '*.scala' -o -name '*.java' \) -type f | LC_ALL=C sort >> $(CLASSES)/$(2).args
	$(1) @$(CLASSES)/$(2).args
endef

# Canned recipe: write a MANIFEST with an Automatic-Module-Name and jar it up.
#   $(1) = module key   $(2) = output jar   $(3) = automatic module name
define jar_module
	@printf 'Automatic-Module-Name: %s\n' '$(3)' > $(CLASSES)/$(1).mf
	jar cfm $(2) $(CLASSES)/$(1).mf -C $(CLASSES)/$(1) .
endef

# ==============================================================================
# Module JARs (release/lib)
# ==============================================================================
INTERFACES_JAR := $(LIB)/scala3-interfaces.jar
SCALA_LIB_JAR  := $(LIB)/scala-library.jar
SCALA3_LIB_JAR := $(LIB)/scala3-library.jar
TASTY_JAR      := $(LIB)/tasty-core.jar
COMPILER_JAR   := $(LIB)/scala3-compiler.jar

# scala3-directives-parser is a standalone module only in newer trees (main).
# Older release trees (3.8.4, 3.9.0-RC1) don't have it — build it only if present.
HAS_DIRECTIVES := $(wildcard directives-parser/src/main/scala)
ifneq ($(HAS_DIRECTIVES),)
DIRECTIVES_JAR := $(LIB)/scala3-directives-parser.jar
endif

# ---- 1. scala3-interfaces (pure Java) ----------------------------------------
$(INTERFACES_JAR): $(DEPS_STAMP) $(shell find interfaces/src -name '*.java')
	@echo ">> scala3-interfaces"
	@rm -rf $(CLASSES)/interfaces && mkdir -p $(CLASSES)/interfaces $(LIB)
	javac $(JAVAC_FLAGS) -d $(CLASSES)/interfaces $(shell find interfaces/src -name '*.java')
	$(call jar_module,interfaces,$@,org.scala.lang.scala3.interfaces)

# ---- 2. scala-library (Scala 3 stdlib: scalac + javac) -----------------------
# Since upstream #27696 the sources of Function3..22 are outside library/src, in
# two versions: library/src-bootstrapped, which is capture checked and which the
# reference compiler cannot compile (3.10.2-RC2 does not finish), and
# library/src-non-bootstrapped. The JVM library is compiled by the reference
# compiler, so it takes the latter; the Scala.js and Scala Native libraries are
# compiled by this tree's compiler, and take the former (LIBRARY_BOOT). Both are
# empty on a tree from before the split.
LIBRARY_BOOT := $(wildcard library/src-bootstrapped)
LIBRARY_DIRS := library/src $(wildcard library/src-non-bootstrapped)
LIBRARY_SRC := $(shell find $(LIBRARY_DIRS) \( -name '*.scala' -o -name '*.java' \) -type f)
# Whatever the tree's library/resources holds goes into the jar, as in upstream's
# build: rootdoc.txt until upstream #26924, rootdoc.md since.
LIBRARY_RES := $(wildcard library/resources/*)
$(SCALA_LIB_JAR): $(COMMON_ARGS) $(DEPS_STAMP) $(LIBRARY_SRC) $(LIBRARY_RES)
	@echo ">> scala-library ($(words $(LIBRARY_SRC)) sources)"
	@rm -rf $(CLASSES)/scala-library && mkdir -p $(CLASSES)/scala-library $(LIB)
	@cp $(COMMON_ARGS) $(CLASSES)/scala-library.args
	@printf '%s\n' -sourcepath library/src -d $(CLASSES)/scala-library >> $(CLASSES)/scala-library.args
	@find $(LIBRARY_DIRS) \( -name '*.scala' -o -name '*.java' \) -type f | LC_ALL=C sort >> $(CLASSES)/scala-library.args
	$(REFC) @$(CLASSES)/scala-library.args
	javac $(JAVAC_FLAGS) -cp $(CLASSES)/scala-library -d $(CLASSES)/scala-library \
	  $(shell find $(LIBRARY_DIRS) -name '*.java')
	cp $(LIBRARY_RES) $(CLASSES)/scala-library/
	@printf '%s\n' \
	  'version.number=$(VERSION)' \
	  'maven.version.number=$(VERSION)' \
	  'copyright.string=Copyright 2002-$(YEAR), LAMP/EPFL' \
	  'shell.banner=%n      ________ ___   / /  ___%n    / __/ __// _ | / /  / _ |%n  __\ \/ /__/ __ |/ /__/ __ |%n /____/\___/_/ |_/____/_/ | |%n                          |/  %s' \
	  > $(CLASSES)/scala-library/library.properties
	@# Overlay the Scala 2.13-derived specialized classes (public tuple/function
	@# fields, $$sp variants) from the reference stdlib, matching the set the sbt
	@# build splices (project/ScalaLibraryFilesToCopy.scala).
	@rm -rf $(BUILD)/refstd && mkdir -p $(BUILD)/refstd
	@cd $(BUILD)/refstd && jar xf $(JARS)/scala-library-$(REF_VERSION).jar
	@# The reference stdlib ships matching .class + .tasty pairs; replace BOTH so
	@# the overlaid classfile stays in sync with its TASTy (avoids -Werror warning).
	@# Skips gracefully on trees without this file (empty lists).
	@# The file may also list `filesToKeep`: companions of copied classes that must
	@# stay as this build compiled them, because they hold Scala 3 members the
	@# reference lacks (`applyUsing` on the FunctionN companions). Each kept
	@# companion's classfile is set aside and put back after the splice, with the
	@# TASTy it shares with its class, which is where those members are read from.
	@rm -rf $(BUILD)/kept && mkdir -p $(BUILD)/kept
	@for K in $$(awk '/filesToKeep/{k=1} k' project/ScalaLibraryFilesToCopy.scala 2>/dev/null | grep -oE '"[^"]+"' | tr -d '"'); do \
	   for F in "$$K.class" "$${K%\$$}.tasty"; do \
	     [ -f "$(CLASSES)/scala-library/$$F" ] || continue; \
	     mkdir -p "$(BUILD)/kept/$$(dirname "$$F")"; \
	     cp "$(CLASSES)/scala-library/$$F" "$(BUILD)/kept/$$F"; \
	   done; \
	 done
	@for E in $$(awk '/filesToKeep/{k=1} !k' project/ScalaLibraryFilesToCopy.scala 2>/dev/null | grep -oE '"[^"]+"' | tr -d '"'); do \
	   d=$$(dirname "$$E"); b=$$(basename "$$E"); \
	   [ -d "$(BUILD)/refstd/$$d" ] || continue; \
	   mkdir -p "$(CLASSES)/scala-library/$$d"; \
	   find "$(CLASSES)/scala-library/$$d" -maxdepth 1 -type f \
	     \( -name "$$b.class" -o -name "$$b\$$*.class" -o -name "$$b.tasty" -o -name "$$b\$$*.tasty" \) \
	     -delete 2>/dev/null || true; \
	   find "$(BUILD)/refstd/$$d" -maxdepth 1 -type f \
	     \( -name "$$b.class" -o -name "$$b\$$*.class" -o -name "$$b.tasty" -o -name "$$b\$$*.tasty" \) \
	     -exec cp {} "$(CLASSES)/scala-library/$$d/" \; ; \
	 done
	@cp -R $(BUILD)/kept/. $(CLASSES)/scala-library/
	@# The class beside a kept companion still comes from the reference, and names
	@# the reference's TASTy; point it at ours, or it is "out of sync" under -Werror.
	@for T in $$(cd $(BUILD)/kept && find . -name '*.tasty' | sed 's|^\./||'); do \
	   java mk/TastySync.java "$(CLASSES)/scala-library/$${T%.tasty}.class" \
	     "$(BUILD)/refstd/$$T" "$(CLASSES)/scala-library/$$T" || exit 1; \
	 done
	$(call jar_module,scala-library,$@,scala.library)

# ---- 3. scala3-library (empty placeholder jar) -------------------------------
$(SCALA3_LIB_JAR): $(DEPS_STAMP)
	@echo ">> scala3-library (empty)"
	@rm -rf $(CLASSES)/scala3-library && mkdir -p $(CLASSES)/scala3-library $(LIB)
	$(call jar_module,scala3-library,$@,org.scala.lang.scala3.library)

# ---- 4. tasty-core ------------------------------------------------------------
TASTY_SRC := $(shell find tasty/src -name '*.scala' -type f)
$(TASTY_JAR): $(COMMON_ARGS) $(SCALA_LIB_JAR) $(TASTY_SRC)
	@echo ">> tasty-core"
	$(call scalac_with,$(REFC),tasty-core,$(SCALA_LIB_JAR),tasty/src)
	$(call jar_module,tasty-core,$@,org.scala.lang.tasty.core)

# ---- 5. scala3-directives-parser (only when the module exists) ---------------
ifneq ($(HAS_DIRECTIVES),)
$(DIRECTIVES_JAR): $(COMMON_ARGS) $(SCALA_LIB_JAR) $(shell find directives-parser/src/main/scala -name '*.scala')
	@echo ">> scala3-directives-parser"
	$(call scalac_with,$(REFC),directives,$(SCALA_LIB_JAR),directives-parser/src/main/scala)
	$(call jar_module,directives,$@,org.scala.lang.scala3.directives.parser)
endif

# ---- 5b. proscala-library (the fork's standard-library additions) ------------
# A tree whose patches add to the standard library (`scala.Literate`,
# `scala.Spreadable`, `scala.annotation.internal.diagnostic`) keeps those sources
# under library-proscala/src, built into a jar of their own — so scala-library.jar
# (and the Scala.js scalalib) is what upstream would build from the same sources,
# and a stock standard library plus this jar is an equivalent classpath. The
# compiler looks these classes up by name and runs without the jar.
HAS_PROSCALA_LIB := $(wildcard library-proscala/src)
ifneq ($(HAS_PROSCALA_LIB),)
PROSCALA_LIB_JAR := $(LIB)/proscala-library.jar
PROSCALA_LIB_SRC := $(shell find library-proscala/src -name '*.scala' -type f)
$(PROSCALA_LIB_JAR): $(COMMON_ARGS) $(SCALA_LIB_JAR) $(PROSCALA_LIB_SRC)
	@echo ">> proscala-library ($(words $(PROSCALA_LIB_SRC)) sources)"
	$(call scalac_with,$(REFC),proscala-library,$(SCALA_LIB_JAR),library-proscala/src)
	$(call jar_module,proscala-library,$@,dev.propensive.proscala.library)
endif

# ---- 6. scala3-compiler (compiler/src + vendored scalajs-ir + javac) ---------
COMPILER_SRC := $(shell find compiler/src compiler/src-scalajs-ir \( -name '*.scala' -o -name '*.java' \) -type f)
COMPILER_CP  := $(call cpjoin,$(SCALA_LIB_JAR) $(INTERFACES_JAR) $(TASTY_JAR) \
  $(TREE_ASM_JARS) $(JARS)/compiler-interface-$(COMPILER_IFACE_VER).jar \
  $(JARS)/util-interface-$(UTIL_IFACE_VER).jar)

# The bolt-code registry is mk/bolt-codes.tel, the record of Proscala's codes
# which the `bolt` repository's index names. The code of each of its keys goes in the jar beside
# reporting.BoltCodes, which reads it under -Zbolt-codes.
# The compiler is not built while any of its messages lacks a code there: a
# message new in this upstream must be assigned one first (bin/proscala-bolt).
# `make BOLT_CHECK=` builds regardless; such messages are then ↯/p.2.1.
BOLT_CODES := mk/bolt-codes.tel
BOLT_CHECK ?= 1

$(COMPILER_JAR): $(COMMON_ARGS) $(SCALA_LIB_JAR) $(INTERFACES_JAR) $(TASTY_JAR) $(COMPILER_SRC) $(BOLT_CODES)
	@echo ">> scala3-compiler ($(words $(COMPILER_SRC)) sources)"
	@if [ -n "$(BOLT_CHECK)" ]; then python3 bin/proscala-bolt --check $(BOLT_CODES) .; fi
	@rm -rf $(CLASSES)/compiler && mkdir -p $(CLASSES)/compiler $(LIB)
	@cp $(COMMON_ARGS) $(CLASSES)/compiler.args
	@printf '%s\n' \
	  '"-Wconf:src=.*src-scalajs-ir/.*&msg=Implicit parameters should be provided with a `using` clause:s"' \
	  '"-Wconf:src=.*src-scalajs-ir/.*&msg=uninitialized` instead:s"' \
	  '"-Wconf:src=.*src-scalajs-ir/.*&msg=object AnyRefMap in package scala\.collection\.mutable is deprecated:s"' \
	  '"-Wconf:src=.*src-scalajs-ir/.*&msg=is deprecated for wildcard arguments of types:s"' \
	  >> $(CLASSES)/compiler.args
	@printf '%s\n' -classpath '$(COMPILER_CP)' -d $(CLASSES)/compiler >> $(CLASSES)/compiler.args
	@find compiler/src compiler/src-scalajs-ir \( -name '*.scala' -o -name '*.java' \) -type f | LC_ALL=C sort >> $(CLASSES)/compiler.args
	$(REFC) @$(CLASSES)/compiler.args
	javac $(JAVAC_FLAGS) -cp "$(COMPILER_CP):$(CLASSES)/compiler" -d $(CLASSES)/compiler \
	  $(shell find compiler/src -name '*.java')
	@printf '%s\n' \
	  'version.number=$(VERSION)' \
	  'maven.version.number=$(VERSION)' \
	  'git.hash=$(GITHASH)' \
	  'copyright.string=Copyright 2002-$(YEAR), LAMP/EPFL' \
	  > $(CLASSES)/compiler/compiler.properties
	@python3 bin/proscala-bolt --keys $(BOLT_CODES) > $(CLASSES)/compiler/dotty/tools/dotc/reporting/bolt-codes.tsv
	@printf 'Automatic-Module-Name: %s\nGit-Hash: %s\n' 'org.scala.lang.scala3.compiler' '$(GITHASH)' \
	  > $(CLASSES)/compiler.mf
	jar cfm $@ $(CLASSES)/compiler.mf -C $(CLASSES)/compiler .

# ==============================================================================
# Downstream modules, compiled with the freshly-built compiler (STAGEC)
# ==============================================================================
STAGE_JARS := $(SCALA_LIB_JAR) $(COMPILER_JAR) $(TASTY_JAR) $(INTERFACES_JAR) \
              $(TREE_ASM_JARS) $(COMPILER_IFACE_JAR) $(UTIL_IFACE_JAR)
STAGE_CP   := $(call cpjoin,$(STAGE_JARS))
STAGEC     := java -cp "$(STAGE_CP)" dotty.tools.dotc.Main

STAGING_JAR         := $(LIB)/scala3-staging.jar
TASTY_INSPECTOR_JAR := $(LIB)/scala3-tasty-inspector.jar
REPL_JAR            := $(LIB)/scala3-repl.jar
SBT_BRIDGE_JAR      := $(LIB)/scala3-sbt-bridge.jar

# ---- 7. scala3-staging --------------------------------------------------------
$(STAGING_JAR): $(COMMON_ARGS) $(STAGE_JARS) $(shell find staging/src -name '*.scala')
	@echo ">> scala3-staging"
	$(call scalac_with,$(STAGEC),staging,$(STAGE_CP),staging/src)
	$(call jar_module,staging,$@,org.scala.lang.scala3.staging)

# ---- 8. scala3-tasty-inspector ------------------------------------------------
$(TASTY_INSPECTOR_JAR): $(COMMON_ARGS) $(STAGE_JARS) $(shell find tasty-inspector/src -name '*.scala')
	@echo ">> scala3-tasty-inspector"
	$(call scalac_with,$(STAGEC),tasty-inspector,$(STAGE_CP),tasty-inspector/src)
	$(call jar_module,tasty-inspector,$@,org.scala.lang.scala3.tasty.inspector)

# ---- 9. scala3-repl -----------------------------------------------------------
REPL_CP := $(call cpjoin,$(STAGE_JARS) $(DIRECTIVES_JAR) $(JLINE_JARS) $(COURSIER_IFACE_JAR) $(REPL_EXTRA_JARS))
$(REPL_JAR): $(COMMON_ARGS) $(STAGE_JARS) $(DIRECTIVES_JAR) $(shell find repl/src -name '*.scala')
	@echo ">> scala3-repl"
	$(call scalac_with,$(STAGEC),repl,$(REPL_CP),repl/src)
	cp -R repl/resources/. $(CLASSES)/repl/
	$(call jar_module,repl,$@,org.scala.lang.scala3.repl)

# ---- 10. scala3-sbt-bridge (pure Java, needs the compiler on classpath) ------
$(SBT_BRIDGE_JAR): $(STAGE_JARS) $(shell find sbt-bridge/src -name '*.java')
	@echo ">> scala3-sbt-bridge"
	@rm -rf $(CLASSES)/sbt-bridge && mkdir -p $(CLASSES)/sbt-bridge $(LIB)
	javac $(JAVAC_FLAGS) -cp "$(STAGE_CP)" -d $(CLASSES)/sbt-bridge \
	  $(shell find sbt-bridge/src -name '*.java')
	cp -R sbt-bridge/resources/. $(CLASSES)/sbt-bridge/
	$(call jar_module,sbt-bridge,$@,org.scala.lang.scala3.sbt.bridge)

# ==============================================================================
# Extra modules: Scala.js libraries + presentation compiler
# ==============================================================================
SJS_SCALALIB_JAR := $(LIB)/scalajs-scalalib_2.13.jar
SJS3_LIB_JAR     := $(LIB)/scala3-library_sjs1.jar
PC_JAR           := $(LIB)/scala3-presentation-compiler.jar
SJS_CP := $(call cpjoin,$(SJS_LIBRARY_JAR) $(SJS_JAVALIB_JAR))

# ---- 11. scala-library-sjs (Scala.js stdlib; .sjsir-only artifact) -----------
# Source set mirrors Build.scala:1188-1211: library-js/src overrides win over
# library/src. BoxesRunTime/Statics/ScalaNumber are excluded from the main pass
# so references to them resolve to library/src's .java stubs (Java statics),
# making callers emit class-targeted static calls; a second pass then compiles
# library-js-aux, whose objects' static forwarders satisfy those calls. (The
# Scala.js deps do NOT provide scala/runtime, so these classes must be shipped
# here or linking anything that reaches them — e.g. TupleN equality, LazyList,
# var-capturing closures — fails with non-existent-class errors.)
#
# The main pass's -sourcepath must NOT include library-js/src: the excluded
# BoxesRunTime.scala/ScalaNumber.scala would be sourcepath-visible there, the
# compiler would resolve them as Scala objects, and every caller (TupleN.equals
# etc.) would emit module-targeted ApplyStatics that nothing provides — an
# unlinkable scalalib. Every other library-js file is compiled explicitly, so
# the sourcepath is only ever consulted for exactly those exclusions, which
# must resolve to library/src's .java stubs.
#
# The IR of the classes the JVM library takes from Scala 2.13 (step 2:
# project/ScalaLibraryFilesToCopy.scala) comes from Scala 2.13 here too, as it
# does in upstream's build (ScalaLibraryPlugin): the compiler reads `Tuple2`,
# `Function1` and the rest from the JVM library, where they are the Scala 2
# classes with their specialized variants, and emits references to
# `Tuple2$mcII$sp` and the like, which the Scala 3 compiler never generates
# from the sources. Without them `(1, 2)` compiles under -scalajs and does not
# link. Whatever else the 2.13 scalalib holds that this one lacks is added as
# well, as upstream adds it. The recipe then fails if a specialized class of
# the JVM library still has no IR.
$(SJS_SCALALIB_JAR): $(COMMON_ARGS) $(STAGE_JARS) $(SJS_LIBRARY_JAR) $(SJS_JAVALIB_JAR) $(SJS_SCALALIB_213) \
                     $(shell find library-js/src library-js-aux/src -type f) $(LIBRARY_SRC)
	@echo ">> scala-library-sjs (Scala.js stdlib)"
	@rm -rf $(CLASSES)/sjs-scalalib $(CLASSES)/sjs-scalalib-jar
	@mkdir -p $(CLASSES)/sjs-scalalib $(CLASSES)/sjs-scalalib-jar $(GEN) $(LIB)
	@(cd library-js/src && find . \( -name '*.scala' -o -name '*.java' \) -type f | sed 's|^\./||') | LC_ALL=C sort > $(GEN)/sjs-js-rel.txt
	@(cd library/src    && find . \( -name '*.scala' -o -name '*.java' \) -type f | sed 's|^\./||') | LC_ALL=C sort > $(GEN)/sjs-lib-rel.txt
	@cp $(COMMON_ARGS) $(CLASSES)/sjs-scalalib.args
	@printf '%s\n' -scalajs '"-Wconf:any:s"' -classpath '$(SJS_CP)' \
	  -sourcepath 'library/src' -d $(CLASSES)/sjs-scalalib >> $(CLASSES)/sjs-scalalib.args
	@grep -vE 'BoxesRunTime.scala|ScalaNumber.scala' $(GEN)/sjs-js-rel.txt | sed 's|^|library-js/src/|' >> $(CLASSES)/sjs-scalalib.args
	@comm -23 $(GEN)/sjs-lib-rel.txt $(GEN)/sjs-js-rel.txt | grep -vE 'BoxesRunTime|ScalaNumber' | sed 's|^|library/src/|' >> $(CLASSES)/sjs-scalalib.args
	@$(if $(LIBRARY_BOOT),(cd $(LIBRARY_BOOT) && find . -name '*.scala' -type f | sed 's|^\./||') | LC_ALL=C sort | comm -23 - $(GEN)/sjs-js-rel.txt | sed 's|^|$(LIBRARY_BOOT)/|' >> $(CLASSES)/sjs-scalalib.args)
	$(STAGEC) @$(CLASSES)/sjs-scalalib.args
	@cp $(COMMON_ARGS) $(CLASSES)/sjs-scalalib-aux.args
	@printf '%s\n' -scalajs '"-Wconf:any:s"' -classpath '$(call cpjoin,$(CLASSES)/sjs-scalalib $(SJS_CP))' \
	  -sourcepath 'library/src' -d $(CLASSES)/sjs-scalalib >> $(CLASSES)/sjs-scalalib-aux.args
	@find library-js-aux/src -name '*.scala' -type f >> $(CLASSES)/sjs-scalalib-aux.args
	$(STAGEC) @$(CLASSES)/sjs-scalalib-aux.args
	@rm -rf $(BUILD)/sjs213 $(BUILD)/sjs-kept && mkdir -p $(BUILD)/sjs213 $(BUILD)/sjs-kept
	@cd $(BUILD)/sjs213 && jar xf $(SJS_SCALALIB_213)
	@# A kept companion (`filesToKeep`) stays as this build compiled it, as in step 2.
	@for K in $$(awk '/filesToKeep/{k=1} k' project/ScalaLibraryFilesToCopy.scala 2>/dev/null | grep -oE '"[^"]+"' | tr -d '"'); do \
	   [ -f "$(CLASSES)/sjs-scalalib/$$K.sjsir" ] || continue; \
	   mkdir -p "$(BUILD)/sjs-kept/$$(dirname "$$K")"; \
	   cp "$(CLASSES)/sjs-scalalib/$$K.sjsir" "$(BUILD)/sjs-kept/$$K.sjsir"; \
	 done
	@for E in $$(awk '/filesToKeep/{k=1} !k' project/ScalaLibraryFilesToCopy.scala 2>/dev/null | grep -oE '"[^"]+"' | tr -d '"'); do \
	   d=$$(dirname "$$E"); b=$$(basename "$$E"); \
	   [ -d "$(BUILD)/sjs213/$$d" ] || continue; \
	   mkdir -p "$(CLASSES)/sjs-scalalib/$$d"; \
	   find "$(CLASSES)/sjs-scalalib/$$d" -maxdepth 1 -type f \
	     \( -name "$$b.sjsir" -o -name "$$b\$$*.sjsir" \) -delete 2>/dev/null || true; \
	   find "$(BUILD)/sjs213/$$d" -maxdepth 1 -type f \
	     \( -name "$$b.sjsir" -o -name "$$b\$$*.sjsir" \) \
	     -exec cp {} "$(CLASSES)/sjs-scalalib/$$d/" \; ; \
	 done
	@cp -R $(BUILD)/sjs-kept/. $(CLASSES)/sjs-scalalib/
	@(cd $(BUILD)/sjs213 && find . -name '*.sjsir' -type f) | while read -r F; do \
	   [ -f "$(CLASSES)/sjs-scalalib/$$F" ] && continue; \
	   mkdir -p "$(CLASSES)/sjs-scalalib/$$(dirname "$$F")"; \
	   cp "$(BUILD)/sjs213/$$F" "$(CLASSES)/sjs-scalalib/$$F"; \
	 done
	@missing=$$(unzip -Z1 $(SCALA_LIB_JAR) | grep -E '\$$sp\.class$$' | sed 's/\.class$$//' | while read -r C; do \
	   [ -f "$(CLASSES)/sjs-scalalib/$$C.sjsir" ] || echo "$$C"; done); \
	 if [ -n "$$missing" ]; then \
	   echo "scala-library-sjs: $$(echo "$$missing" | wc -l | tr -d ' ') specialized classes of scala-library have no Scala.js IR, so code using them would not link:" >&2; \
	   echo "$$missing" | head -20 >&2; exit 1; \
	 fi
	@# Keep only .sjsir plus the UnitOps / AnonFunctionXXL class+tasty entries — and, on WASM
	@# trees, the WASI facades' class+tasty: downstream compiles must load those symbols from
	@# Tasty (not Scala 2 classfiles), or sealed-children enumeration loses declaration order
	@# and source spans, and WitCodeGen emits variant descriptors with the cases misordered
	@# (e.g. wasi:http's `method` alphabetized, so `get` encodes as the `post` discriminant).
	cd $(CLASSES)/sjs-scalalib && jar cf $@ $$(find . \( -name '*.sjsir' \
	  -o -name 'UnitOps.tasty' -o -name 'UnitOps.class' -o -name 'UnitOps$$.class' \
	  -o -name 'AnonFunctionXXL.tasty' -o -name 'AnonFunctionXXL.class' \
	  -o -path './scala/scalajs/wasi/*' \( -name '*.tasty' -o -name '*.class' \) \) -type f)

# ---- 12. scala3-library-sjs (empty placeholder jar) --------------------------
$(SJS3_LIB_JAR): $(DEPS_STAMP)
	@echo ">> scala3-library-sjs (empty)"
	@rm -rf $(CLASSES)/sjs3-library && mkdir -p $(CLASSES)/sjs3-library $(LIB)
	$(call jar_module,sjs3-library,$@,org.scala.lang.scala3.library.sjs1)

# ---- 12b. scalajs-library + scala.scalajs.wit (WASM trees only) ---------------
# Upstream vendors Scala.js 1.20.2; the scala-wasm fork bumps it to
# $(SCALAJS_VERSION) (1.22.0-wasm.*) and adds the WASM runtime. Proscala's WIT
# support lives in library-js (scala.scalajs.wit: witImportCall + the wit* type
# markers), but downstream code resolves those against the *scalajs-library* on
# its classpath — so the published library must carry them. Recompile that one
# package for Scala 2.13 with the scala-wasm scalajs-compiler and splice it into
# a copy of the downloaded library. (`Class[?]` -> `Class[_]` for 2.13.)
ifneq ($(WIT_SRC),)
SCALA2_COMPILER := $(JARS)/scala-compiler-$(SCALA2_VERSION).jar
SCALA2_REFLECT  := $(JARS)/scala-reflect-$(SCALA2_VERSION).jar
SCALA2_LIBRARY  := $(JARS)/scala-library-$(SCALA2_VERSION).jar
SJS_PLUGIN      := $(JARS)/scalajs-compiler_$(SCALA2_VERSION)-$(SCALAJS_VERSION).jar
SJS_LIB_SHIP    := $(LIB)/scalajs-library_2.13-$(SCALAJS_VERSION).jar

$(SJS_LIB_SHIP): $(SJS_LIBRARY_JAR) $(SJS_JAVALIB_JAR) $(SCALA2_COMPILER) $(SCALA2_REFLECT) $(SCALA2_LIBRARY) $(SJS_PLUGIN) $(WIT_SRC)
	@echo ">> scalajs-library (+ scala.scalajs.wit)"
	@rm -rf $(GEN)/wit && mkdir -p $(GEN)/wit/src $(GEN)/wit/out $(LIB)
	@sed 's/Class\[?\]/Class[_]/g' $(WIT_SRC) > $(GEN)/wit/src/package.scala
	java -cp $(call cpjoin,$(SCALA2_COMPILER) $(SCALA2_REFLECT) $(SCALA2_LIBRARY)) scala.tools.nsc.Main \
	  -Xplugin:$(SJS_PLUGIN) \
	  -classpath $(call cpjoin,$(SCALA2_LIBRARY) $(SJS_LIBRARY_JAR) $(SJS_JAVALIB_JAR)) \
	  -d $(GEN)/wit/out $(GEN)/wit/src/package.scala
	@cp $(SJS_LIBRARY_JAR) $@
	@# Drop the library's Scala-2-compiled copies of the WASI facades: the scalalib ships them
	@# compiled by the stage compiler (with Tasty), and a single provenance keeps the compile-time
	@# symbols, the linked .sjsir and the WIT variant-case order consistent.
	@zip -qd $@ 'scala/scalajs/wasi/*' 2>/dev/null || true
	cd $(GEN)/wit/out && jar uf $@ $$(find scala/scalajs/wit \( -name 'package*.class' -o -name 'package*.sjsir' \) -type f)
endif

# ---- 12c. tasty-core for Scala.js and Scala Native ----------------------------
# The TASTy reader (tasty/src) has no platform-specific source, so it is compiled
# for the other two platforms as proscala-library is in 12a — typed against the
# JVM scala-library's TASTy plus the platform's own stdlib — so that a tool
# reading TASTy can be cross-compiled without depending on the compiler. On a
# WASM tree the Scala.js library must be the wit-baked one from 12b: the WASM
# backend's lowering reaches for `scala.scalajs.wit.witImportCall`, which the
# downloaded library lacks (a crash in genSJSIR). The Native variant goes through
# the stock nscplugin (12d), hence STAGEC: the plugin runs only on the compiler
# version it was built against, which the reference compiler is not.
SJS_TYPING_LIB := $(if $(WIT_SRC),$(SJS_LIB_SHIP),$(SJS_LIBRARY_JAR))
TASTY_SJS_JAR  := $(LIB)/tasty-core_sjs1.jar
$(TASTY_SJS_JAR): $(COMMON_ARGS) $(STAGE_JARS) $(SJS_TYPING_LIB) $(SJS_JAVALIB_JAR) $(TASTY_SRC)
	@echo ">> tasty-core-sjs"
	$(call scalac_with,$(STAGEC) -scalajs,tasty-core-sjs,$(call cpjoin,$(SCALA_LIB_JAR) $(SJS_TYPING_LIB) $(SJS_JAVALIB_JAR)),tasty/src)
	$(call jar_module,tasty-core-sjs,$@,org.scala.lang.tasty.core.sjs1)

# ---- 12a. proscala-library-sjs (the additions, for Scala.js) -----------------
# The same sources as proscala-library, compiled for Scala.js the way a
# downstream Scala.js project is: typed against the JVM scala-library's TASTy
# plus the Scala.js library and javalib (the scalalib's .sjsir only matters at
# link time). The jar keeps its .class, .tasty and .sjsir like any Scala.js
# Scala 3 artifact. Like tasty-core-sjs it is typed against $(SJS_TYPING_LIB),
# and so comes after 12b: a source with a method body (`Gatherable.gather`)
# sends the WASM backend looking for `witImportCall`.
ifneq ($(HAS_PROSCALA_LIB),)
PROSCALA_SJS_LIB_JAR := $(LIB)/proscala-library_sjs1.jar
$(PROSCALA_SJS_LIB_JAR): $(COMMON_ARGS) $(STAGE_JARS) $(SJS_TYPING_LIB) $(SJS_JAVALIB_JAR) $(PROSCALA_LIB_SRC)
	@echo ">> proscala-library-sjs"
	@rm -rf $(CLASSES)/proscala-library-sjs && mkdir -p $(CLASSES)/proscala-library-sjs
	@cp $(COMMON_ARGS) $(CLASSES)/proscala-library-sjs.args
	@printf '%s\n' -scalajs -classpath '$(call cpjoin,$(SCALA_LIB_JAR) $(SJS_TYPING_LIB) $(SJS_JAVALIB_JAR))' \
	  -d $(CLASSES)/proscala-library-sjs >> $(CLASSES)/proscala-library-sjs.args
	@printf '%s\n' $(sort $(PROSCALA_LIB_SRC)) >> $(CLASSES)/proscala-library-sjs.args
	$(STAGEC) @$(CLASSES)/proscala-library-sjs.args
	$(call jar_module,proscala-library-sjs,$@,dev.propensive.proscala.library.sjs1)
endif

# ---- 12d. Scala Native: the plugin, the standard library, and our two modules -
# Everything Scala Native needs which depends on the Scala version is built here,
# with this tree's own compiler, from Scala Native's sources at $(SN_VERSION)
# (bin/proscala-native lays them out, and says how each step follows Scala
# Native's sbt build):
#
#   nscplugin.jar            the compiler plugin, which lowers to NIR. Its sources
#                            hold one file written for a range of compiler
#                            versions; the one for this tree's is chosen.
#   scalalib_native0.5.jar   the standard library as NIR: this tree's library/src
#                            with Scala Native's patches, plus the specialised
#                            classes from its 2.13 library. NIR only, as Scala
#                            Native ships it: code is typed against scala-library.
#
# and then tasty-core and proscala-library, compiled with that plugin. Those two
# keep .class, .tasty and .nir, like any Scala Native Scala 3 artifact. The
# runtime jars are compile-time only and are not shipped: a consumer resolves
# them from Maven Central at $(SN_VERSION).
SN_SRC        := $(BUILD)/scala-native
SN_SRC_STAMP  := $(SN_SRC)/.stamp
NSCPLUGIN_JAR := $(LIB)/nscplugin.jar
SN_STDLIB_JAR := $(LIB)/scalalib_native0.5.jar
SN_PLUGIN_SRC := $(GEN)/nscplugin
SN_STDLIB_SRC := $(GEN)/native-stdlib

$(SN_SRC_STAMP): $(DEPS_STAMP)
	@rm -rf $(SN_SRC) && mkdir -p $(SN_SRC)
	@tar xzf $(SN_SRC_TGZ) --strip-components=1 -C $(SN_SRC) \
	  $(foreach d,nscplugin nir util scalalib project/Build.scala,scala-native-$(SN_VERSION)/$(d))
	@touch $@

$(NSCPLUGIN_JAR): $(STAGE_JARS) $(SN_SRC_STAMP) bin/proscala-native
	@echo ">> nscplugin (Scala Native $(SN_VERSION))"
	@rm -rf $(CLASSES)/nscplugin && mkdir -p $(CLASSES)/nscplugin $(GEN) $(LIB)
	@bin/proscala-native plugin-src $(SN_SRC) $(SN_VERSION) $(VERSION) $(SN_PLUGIN_SRC) $(SN_SCALA_VERSION)
	@printf '%s\n' -encoding UTF8 '"-Wconf:any:s"' -classpath '$(STAGE_CP)' -d $(CLASSES)/nscplugin \
	  > $(CLASSES)/nscplugin.args
	@find $(SN_PLUGIN_SRC) -name '*.scala' -type f | LC_ALL=C sort >> $(CLASSES)/nscplugin.args
	$(STAGEC) @$(CLASSES)/nscplugin.args
	@cp $(SN_PLUGIN_SRC)/scalac-plugin.xml $(SN_PLUGIN_SRC)/plugin.properties $(CLASSES)/nscplugin/
	$(call jar_module,nscplugin,$@,dev.propensive.proscala.nscplugin)

SN_CP         := $(call cpjoin,$(SCALA_LIB_JAR) $(SN_RUNTIME_JARS))
STAGEC_NATIVE := $(STAGEC) -Xplugin:$(NSCPLUGIN_JAR)

# Scala Native's options for it: explicit nulls as the library is written for,
# every warning silenced (the sources are not ours to tidy), and positions in
# the NIR relative to the sources, not to where this tree happens to be.
$(SN_STDLIB_JAR): $(STAGE_JARS) $(NSCPLUGIN_JAR) $(SN_RUNTIME_JARS) $(SN_SCALALIB_213) $(SN_SRC_STAMP) \
                  $(LIBRARY_SRC) bin/proscala-native
	@echo ">> scalalib-native (Scala Native stdlib)"
	@rm -rf $(CLASSES)/native-stdlib && mkdir -p $(CLASSES)/native-stdlib $(GEN) $(LIB)
	@bin/proscala-native stdlib-src $(SN_SRC) $(SN_SCALA_VERSION) library/src $(SN_STDLIB_SRC)
	@$(if $(LIBRARY_BOOT),cp -R $(LIBRARY_BOOT)/. $(SN_STDLIB_SRC)/)
	@printf '%s\n' -encoding UTF8 -language:implicitConversions -Yexplicit-nulls '"-Wconf:any:s"' \
	  -Xplugin:$(NSCPLUGIN_JAR) '-P:scalanative:positionRelativizationPaths:$(SN_STDLIB_SRC)' \
	  -classpath '$(call cpjoin,$(SN_RUNTIME_JARS))' -sourcepath $(SN_STDLIB_SRC) -d $(CLASSES)/native-stdlib \
	  > $(CLASSES)/native-stdlib.args
	@find $(SN_STDLIB_SRC) \( -name '*.scala' -o -name '*.java' \) -type f | LC_ALL=C sort >> $(CLASSES)/native-stdlib.args
	$(STAGEC) @$(CLASSES)/native-stdlib.args
	@bin/proscala-native stdlib-jar $(CLASSES)/native-stdlib $(SN_SCALALIB_213) $(SN_SRC) $@

TASTY_NATIVE_JAR := $(LIB)/tasty-core_native0.5.jar
$(TASTY_NATIVE_JAR): $(COMMON_ARGS) $(STAGE_JARS) $(NSCPLUGIN_JAR) $(SN_RUNTIME_JARS) $(TASTY_SRC)
	@echo ">> tasty-core-native"
	$(call scalac_with,$(STAGEC_NATIVE),tasty-core-native,$(SN_CP),tasty/src)
	$(call jar_module,tasty-core-native,$@,org.scala.lang.tasty.core.native)

ifneq ($(HAS_PROSCALA_LIB),)
PROSCALA_NATIVE_LIB_JAR := $(LIB)/proscala-library_native0.5.jar
$(PROSCALA_NATIVE_LIB_JAR): $(COMMON_ARGS) $(STAGE_JARS) $(NSCPLUGIN_JAR) $(SN_RUNTIME_JARS) $(PROSCALA_LIB_SRC)
	@echo ">> proscala-library-native"
	$(call scalac_with,$(STAGEC_NATIVE),proscala-library-native,$(SN_CP),library-proscala/src)
	$(call jar_module,proscala-library-native,$@,dev.propensive.proscala.library.native)
endif

# ---- 13. scala3-presentation-compiler ----------------------------------------
# Generates dotty.tools.pc.buildinfo.BuildInfo and compiles the shaded
# mtags-shared sources (protobuf remap + unsafe-nulls, per project/Shading.scala)
# alongside presentation-compiler/src.
PC_CP := $(call cpjoin,$(STAGE_JARS) $(DIRECTIVES_JAR) $(LZ4_JAR) $(COURSIER_IFACE_JAR) \
  $(MTAGS_IFACE_JAR) $(GUAVA_JARS) $(LSP4J_JARS))
$(PC_JAR): $(COMMON_ARGS) $(STAGE_JARS) $(DEPS_STAMP) $(shell find presentation-compiler/src -name '*.scala')
	@echo ">> scala3-presentation-compiler"
	@rm -rf $(CLASSES)/pc $(GEN)/pc-mtags $(GEN)/pc-buildinfo
	@mkdir -p $(CLASSES)/pc $(GEN)/pc-mtags $(GEN)/pc-buildinfo/dotty/tools/pc/buildinfo $(LIB)
	@printf '%s\n' 'package dotty.tools.pc.buildinfo' \
	  'object BuildInfo {' '  val scalaVersion: String = "$(VERSION)"' \
	  '  val version: String = "$(VERSION)"' '}' \
	  > $(GEN)/pc-buildinfo/dotty/tools/pc/buildinfo/BuildInfo.scala
	@rm -rf $(BUILD)/mtags-shared && mkdir -p $(BUILD)/mtags-shared
	@cd $(BUILD)/mtags-shared && jar xf $(MTAGS_SHARED_SRC)
	@cd $(BUILD)/mtags-shared && find . -name '*.scala' -type f | while read f; do \
	   rel=$${f#./}; mkdir -p "$(GEN)/pc-mtags/$$(dirname "$$rel")"; \
	   sed -e 's|import com.google.protobuf.CodedInputStream|import dotty.tools.dotc.semanticdb.internal.SemanticdbInputStream as CodedInputStream|' \
	       -e 's|import com.google.protobuf.CodedOutputStream|import dotty.tools.dotc.semanticdb.internal.SemanticdbOutputStream as CodedOutputStream|' "$$f" \
	   | awk '{ if (found && !done && $$0 !~ /^[ \t]*$$/ && $$0 !~ /^package /) { print "import scala.language.unsafeNulls"; done=1 } print $$0; if (!found && $$0 ~ /^package /) found=1 }' \
	   > "$(GEN)/pc-mtags/$$rel"; \
	 done
	@cp $(COMMON_ARGS) $(CLASSES)/pc.args
	@printf '%s\n' '"-Wconf:src=.*/scala/meta/internal/.*:s"' -classpath '$(PC_CP)' -d $(CLASSES)/pc >> $(CLASSES)/pc.args
	@find presentation-compiler/src $(GEN)/pc-buildinfo $(GEN)/pc-mtags -name '*.scala' -type f | LC_ALL=C sort >> $(CLASSES)/pc.args
	$(STAGEC) @$(CLASSES)/pc.args
	$(call jar_module,pc,$@,org.scala.lang.scala3.presentation.compiler)

# ==============================================================================
# Aggregate targets
# ==============================================================================
STAGE1_JARS := $(INTERFACES_JAR) $(SCALA_LIB_JAR) $(SCALA3_LIB_JAR) $(TASTY_JAR) \
               $(DIRECTIVES_JAR) $(COMPILER_JAR)
STAGE2_JARS := $(STAGING_JAR) $(TASTY_INSPECTOR_JAR) $(REPL_JAR) $(SBT_BRIDGE_JAR)
EXTRA_JARS  := $(SJS_SCALALIB_JAR) $(SJS3_LIB_JAR) $(PC_JAR) $(PROSCALA_LIB_JAR) $(PROSCALA_SJS_LIB_JAR) \
               $(TASTY_SJS_JAR) $(NSCPLUGIN_JAR) $(SN_STDLIB_JAR) $(TASTY_NATIVE_JAR) $(PROSCALA_NATIVE_LIB_JAR)

.PHONY: stage1
stage1: $(STAGE1_JARS)

.PHONY: stage2
stage2: $(STAGE2_JARS)

.PHONY: extra
extra: $(EXTRA_JARS)

# Third-party runtime jars shipped alongside the built modules on the classpath.
THIRDPARTY_JARS := $(TREE_ASM_JARS) $(COMPILER_IFACE_JAR) $(UTIL_IFACE_JAR) \
  $(JLINE_JARS) $(COURSIER_IFACE_JAR) $(LZ4_JAR) $(GUAVA_JARS) $(MTAGS_IFACE_JAR) \
  $(LSP4J_JARS) $(SJS_LIBRARY_JAR) $(SJS_JAVALIB_JAR) $(REPL_EXTRA_JARS)

# The Scala.js / scala-wasm runtime jars are part of the published distribution
# (they pair with our own Scala.js libraries so downloaded releases can run
# Scala.js / WASM output), so they go in lib/ with the jars we build. Every other
# third-party jar is a build/runtime dependency that stays in deps/, unpublished.
SJS_RUNTIME_JARS := $(SJS_LIBRARY_JAR) $(SJS_JAVALIB_JAR)
DEP_ONLY_JARS    := $(filter-out $(SJS_RUNTIME_JARS),$(THIRDPARTY_JARS))

# ---- Launcher scripts --------------------------------------------------------
SCALAC_LAUNCHER := $(BIN)/scalac
SCALA_LAUNCHER  := $(BIN)/scala

$(SCALAC_LAUNCHER): Makefile
	@mkdir -p $(BIN)
	@printf '%s\n' \
	  '#!/usr/bin/env bash' \
	  '# Simplified scalac launcher — runs the built compiler over release/lib.' \
	  'PROG_HOME="$$(cd "$$(dirname "$${BASH_SOURCE[0]}")/.." && pwd)"' \
	  'exec java -Dscala.usejavacp=true -cp "$$PROG_HOME/lib/*:$$PROG_HOME/deps/*" dotty.tools.MainGenericCompiler "$$@"' \
	  > $@
	@chmod +x $@

$(SCALA_LAUNCHER): Makefile
	@mkdir -p $(BIN)
	@printf '%s\n' \
	  '#!/usr/bin/env bash' \
	  '# Simplified scala launcher — starts the REPL (dotty.tools.repl.Main).' \
	  '# Extra classpath entries can be added via SCALA_CP, e.g. SCALA_CP=out scala.' \
	  'PROG_HOME="$$(cd "$$(dirname "$${BASH_SOURCE[0]}")/.." && pwd)"' \
	  'CP="$$PROG_HOME/lib/*:$$PROG_HOME/deps/*"; [ -n "$$SCALA_CP" ] && CP="$$CP:$$SCALA_CP"' \
	  'exec java -Dscala.usejavacp=true -cp "$$CP" dotty.tools.repl.Main "$$@"' \
	  > $@
	@chmod +x $@

.PHONY: launchers
launchers: $(SCALAC_LAUNCHER) $(SCALA_LAUNCHER)

.PHONY: clean
clean:
	rm -rf $(CLASSES) $(GEN) $(RELEASE)

.PHONY: distclean
distclean:
	rm -rf $(BUILD) $(RELEASE)

# Full release: all module jars + third-party runtime jars + launchers in release/.
.PHONY: release
release: stage1 stage2 extra launchers $(if $(WIT_SRC),$(SJS_LIB_SHIP))
	@mkdir -p $(DEPS)
	@cp $(DEP_ONLY_JARS) $(DEPS)/
	@# scalajs-javalib always; scalajs-library only when it isn't the wit-baked
	@# one already built into $(LIB) by the SJS_LIB_SHIP recipe.
	@cp $(SJS_JAVALIB_JAR) $(if $(WIT_SRC),,$(SJS_LIBRARY_JAR)) $(LIB)/
	@echo ""
	@echo "Release built in $(RELEASE)"
	@echo "  published : $(words $(STAGE1_JARS) $(STAGE2_JARS) $(EXTRA_JARS) $(SJS_RUNTIME_JARS)) jars in $(LIB)"
	@echo "  deps      : $(words $(DEP_ONLY_JARS)) third-party jars in $(DEPS)"
	@echo "  launcher: $(BIN)/scalac  $(BIN)/scala"

# ---- Distribution tarball ----------------------------------------------------
# Bundle the published jars (release/<branch>/lib) into a single archive with a
# top-level lib/ folder. A published release attaches this alongside the loose
# jars (`release-jars`, mk/publish.mk). Third-party deps (release/<branch>/deps)
# are not included.
TARBALL := $(RELEASE)/proscala-$(VERSION).tar.gz
.PHONY: tarball
tarball: release
	@rm -f $(TARBALL)
	@tar -czf $(TARBALL) -C $(RELEASE) lib
	@echo "  tarball : $(TARBALL)"

# ---- Release artefacts (jars under Maven names, a Maven repository) -----------
# Included last: it names the module jars, $(HAS_DIRECTIVES) and the classpath
# version variables above, and adds only `release-jars` and `maven-repo`.
include $(ROOT)/mk/publish.mk
