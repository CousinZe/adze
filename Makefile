# Headless build for Adze, mirroring .idea/modules/*.iml.
# Requires GNU Make >= 3.81, a POSIX shell with coreutils, and JDK >= 25 on PATH.
# Run `python3 dependencies.py` first to populate lib/.

THIS_MAKEFILE := $(lastword $(MAKEFILE_LIST))

.DEFAULT_GOAL := compile
.DELETE_ON_ERROR:
.SUFFIXES:

# ---------------------------------------------------------------------------
# Configuration (override on the command line or via environment)
# ---------------------------------------------------------------------------

JAVA    ?= java
JAVAC   ?= javac
JAR     ?= jar
JAVADOC ?= javadoc

JAVA_RELEASE  ?= 25
# -module: module names like club.doki7.adze.ch01 trip the trailing-digit lint.
JAVAC_FLAGS   ?= --release $(JAVA_RELEASE) -encoding UTF-8 -g -parameters -Xlint:all,-module
JAVADOC_FLAGS ?= --release $(JAVA_RELEASE) -encoding UTF-8 -docencoding UTF-8 -charset UTF-8 \
                 -quiet -notimestamp -Xdoclint:all,-missing
JUNIT_FLAGS   ?= --disable-banner --details=tree
MAIN_CLASS    ?=
OUT           ?= out/make
# auto | always | never; auto colors only when stdout is a TTY and NO_COLOR is unset.
COLOR         ?= auto

# Assertions are an invariant check here.
TEST_JAVA_FLAGS ?= -ea

ifeq ($(strip $(OUT)),)
  $(error OUT must not be empty)
endif

# ---------------------------------------------------------------------------
# Modules -- keep in sync with .idea/modules/*.iml and */main/module-info.java
# ---------------------------------------------------------------------------

MODULES := common ch01 ch02

common_JMOD := club.doki7.adze.common
common_PKG  := club.doki7.adze
common_DEPS :=
common_LIBS := annotations kala

ch01_JMOD := club.doki7.adze.ch01
ch01_PKG  := club.doki7.adze.ch01
ch01_DEPS := common
ch01_LIBS := kala

ch02_JMOD := club.doki7.adze.ch02
ch02_PKG  := club.doki7.adze.ch02
ch02_DEPS := common
ch02_LIBS := kala

TEST_LIBS := junit
TEST_READS := org.junit.jupiter.api org.junit.jupiter.params
# `requires static` only; excluded from fat-jar.
STATIC_LIBS := annotations

# ---------------------------------------------------------------------------
# Kbuild-style output: `make V=1` for full commands, `make -s` for silence
# ---------------------------------------------------------------------------

ifeq ("$(origin V)", "command line")
  KBUILD_VERBOSE := $(V)
endif
ifndef KBUILD_VERBOSE
  KBUILD_VERBOSE := 0
endif

ifeq ($(KBUILD_VERBOSE),1)
  quiet :=
  Q :=
else
  quiet := quiet_
  Q := @
endif

# Short flags lead MAKEFLAGS; only inspect that word.
ifneq ($(findstring s,$(firstword -$(MAKEFLAGS))),)
  quiet := silent_
endif

squote := '
escsq    = $(subst $(squote),'\$(squote)',$(1))

ifeq ($(COLOR),always)
  color-test := true
else ifeq ($(COLOR),never)
  color-test := false
else
  color-test := [ -t 1 ] && [ -z "$${NO_COLOR-}" ]
endif

# Prints "  TAG     args" with TAG in bold cyan.
tag-echo = if $(color-test); then c1='\033[1;36m' c0='\033[0m'; else c1= c0=; fi; \
           printf '  %b%-7s%b %s\n' "$$c1" '$(call escsq,$(firstword $(1)))' "$$c0" \
                  '$(call escsq,$(wordlist 2,$(words $(1)),$(1)))'

echo-cmd = $(if $($(quiet)cmd_$(1)),$(if $(filter quiet_,$(quiet)),$(call tag-echo,$($(quiet)cmd_$(1))),echo '  $(call escsq,$($(quiet)cmd_$(1)))');)
cmd      = @set -e; $(echo-cmd) $(cmd_$(1))

# ---------------------------------------------------------------------------
# Helpers
# ---------------------------------------------------------------------------

empty :=
space := $(empty) $(empty)
comma := ,

# Java always uses ';' on Windows, even under MSYS/Cygwin shells.
ifeq ($(OS),Windows_NT)
  PATHSEP := ;
else
  PATHSEP := :
endif

join-path  = $(subst $(space),$(PATHSEP),$(strip $(1)))
join-comma = $(subst $(space),$(comma),$(strip $(1)))
rwildcard  = $(foreach d,$(wildcard $(1)/*),$(call rwildcard,$(d),$(2)) $(filter $(2),$(d)))

mod-deps = $(sort $(foreach d,$($(1)_DEPS),$(d) $(call mod-deps,$(d))))
mod-libs = $(sort $(foreach m,$(1) $(call mod-deps,$(1)),$($(m)_LIBS)))
lib-dirs = $(foreach l,$(1),lib/$(l)/classes)
lib-jars = $(foreach l,$(1),$(wildcard lib/$(l)/classes/*.jar))
pkg-dir  = $(subst .,/,$($(1)_PKG))

# ---------------------------------------------------------------------------
# Commands
# ---------------------------------------------------------------------------

quiet_cmd_javac = JAVAC   $(MOD)
      cmd_javac = rm -rf $(OUT)/classes/$(MOD) && mkdir -p $(@D) && \
                  $(JAVAC) $(JAVAC_FLAGS) -d $(OUT)/classes/$(MOD) \
                  $(if $($(MOD)_MP),--module-path "$($(MOD)_MP)") $($(MOD)_SRCS)

quiet_cmd_resc = CP      $(MOD)/resc
      cmd_resc = mkdir -p $(OUT)/classes/$(MOD)/resc/$(MOD) && \
        cp -R $(MOD)/resc/. $(OUT)/classes/$(MOD)/resc/$(MOD)/

quiet_cmd_javac_test = JAVAC   $(MOD)/test
      cmd_javac_test = rm -rf $(OUT)/test-classes/$(MOD) && \
                       $(JAVAC) $(JAVAC_FLAGS) -d $(OUT)/test-classes/$(MOD) \
                       --module-path "$($(MOD)_TEST_MP)" \
                       --add-modules org.junit.jupiter \
                       --patch-module $($(MOD)_JMOD)=$(MOD)/test \
                       $(foreach m,$(TEST_READS),--add-reads $($(MOD)_JMOD)=$(m)) \
                       $($(MOD)_TEST_SRCS)

quiet_cmd_resc_test = CP      $(MOD)/test-resc
      cmd_resc_test = mkdir -p $(OUT)/test-classes/$(MOD)/resc/$(MOD) && \
              cp -R $(MOD)/test-resc/. $(OUT)/test-classes/$(MOD)/resc/$(MOD)/

quiet_cmd_junit = TEST    $(MOD)
      cmd_junit = $(JAVA) $(TEST_JAVA_FLAGS) \
          --module-path "$($(MOD)_TEST_MP)" \
          --add-modules $($(MOD)_JMOD),org.junit.jupiter \
          --patch-module $($(MOD)_JMOD)=$(OUT)/test-classes/$(MOD) \
          $(foreach m,$(TEST_READS),--add-reads $($(MOD)_JMOD)=$(m)) \
          $(foreach p,$($(MOD)_TEST_PKGS),--add-opens $($(MOD)_JMOD)/$(p)=org.junit.platform.commons) \
          --module org.junit.platform.console/org.junit.platform.console.ConsoleLauncher \
          execute $(JUNIT_FLAGS) --select-module $($(MOD)_JMOD) --fail-if-no-tests

quiet_cmd_notest = TEST    no test sources
      cmd_notest = :

quiet_cmd_jar = JAR     $@
      cmd_jar = mkdir -p $(@D) && rm -f $@ && \
                $(JAR) --create --file $@ -C $(OUT)/classes/$(MOD) .

# Fat jar runs on the class path; module descriptors and signatures would conflict.
quiet_cmd_fat_stage = GEN     $(FAT_DIR)
      cmd_fat_stage = rm -rf $(FAT_DIR) && mkdir -p $(FAT_DIR) && \
                      $(foreach j,$(call lib-jars,$(FAT_LIBS)),$(JAR) --extract --file $(j) --dir $(FAT_DIR) &&) \
                      $(foreach m,$(MODULES),cp -R $(OUT)/classes/$(m)/. $(FAT_DIR)/ &&) \
                      rm -f $(FAT_DIR)/module-info.class $(FAT_DIR)/META-INF/versions/*/module-info.class \
                            $(FAT_DIR)/META-INF/MANIFEST.MF $(FAT_DIR)/META-INF/INDEX.LIST \
                            $(FAT_DIR)/META-INF/*.SF $(FAT_DIR)/META-INF/*.RSA \
                            $(FAT_DIR)/META-INF/*.DSA $(FAT_DIR)/META-INF/*.EC

quiet_cmd_fat_jar = JAR     $@
      cmd_fat_jar = mkdir -p $(@D) && rm -f $@ && \
                    $(JAR) --create --file $@ $(if $(MAIN_CLASS),--main-class $(MAIN_CLASS)) -C $(FAT_DIR) .

# javadoc needs a standard <module>/<package path> layout, which packagePrefix breaks.
quiet_cmd_doc_src = GEN     $(DOC_SRC)
      cmd_doc_src = rm -rf $(DOC_SRC) && \
                    $(foreach m,$(MODULES),mkdir -p $(DOC_SRC)/$($(m)_JMOD)/$(call pkg-dir,$(m)) && \
                    cp -R $(m)/main/. $(DOC_SRC)/$($(m)_JMOD)/$(call pkg-dir,$(m))/ && \
                    mv $(DOC_SRC)/$($(m)_JMOD)/$(call pkg-dir,$(m))/module-info.java $(DOC_SRC)/$($(m)_JMOD)/ &&) :

quiet_cmd_javadoc = JAVADOC $(DOC_DIR)
      cmd_javadoc = rm -rf $(DOC_DIR) && \
                    $(JAVADOC) $(JAVADOC_FLAGS) -d $(DOC_DIR) --module-source-path $(DOC_SRC) \
                    --module-path "$(call join-path,$(call lib-dirs,$(DOC_LIBS)))" \
                    --module $(call join-comma,$(foreach m,$(MODULES),$($(m)_JMOD)))

# Only remove what this Makefile produces; $(OUT) may be shared (e.g. IntelliJ's out/).
CLEAN_DIRS := classes test-classes stamp jar fat doc-src doc

quiet_cmd_clean = CLEAN   $(OUT)
      cmd_clean = rm -rf $(addprefix $(OUT)/,$(CLEAN_DIRS))

# ---------------------------------------------------------------------------
# Per-module rules
# ---------------------------------------------------------------------------

define module-rules
$(1)_SRCS      := $$(call rwildcard,$(1)/main,%.java)
$(1)_RESC      := $$(call rwildcard,$(1)/resc,%)
$(1)_TEST_SRCS := $$(call rwildcard,$(1)/test,%.java)
$(1)_TEST_RESC := $$(call rwildcard,$(1)/test-resc,%)
$(1)_MP        := $$(call join-path,$$(foreach d,$$(call mod-deps,$(1)),$$(OUT)/classes/$$(d)) \
                  $$(call lib-dirs,$$(call mod-libs,$(1))))
$(1)_TEST_MP := $$(call join-path,$$(foreach d,$(1) $$(call mod-deps,$(1)),$$(OUT)/classes/$$(d)) \
                 $$(call lib-dirs,$$(sort $$(call mod-libs,$(1)) $$(TEST_LIBS))))

# Keep package discovery recursive: expanding $(shell) while reading this file
# makes GnuWin32 make run sed with empty stdin for modules without tests.
$(1)_TEST_PKGS = $$(sort $$(subst ;,,$$(shell sed -n 's/^package //p' $$($(1)_TEST_SRCS))))

$$(OUT)/stamp/$(1).classes: MOD := $(1)
$$(OUT)/stamp/$(1).classes: $$($(1)_SRCS) $$($(1)_RESC) \
                            $$(foreach d,$$($(1)_DEPS),$$(OUT)/stamp/$$(d).classes) \
                            $$(call lib-dirs,$$(call mod-libs,$(1))) $$(THIS_MAKEFILE)
	$$(call cmd,javac)
	$$(if $$($(1)_RESC),$$(call cmd,resc))
	@touch $$@

$$(OUT)/stamp/$(1).test-classes: MOD := $(1)
$$(OUT)/stamp/$(1).test-classes: $$($(1)_TEST_SRCS) $$($(1)_TEST_RESC) $$(OUT)/stamp/$(1).classes \
                                 $$(call lib-dirs,$$(TEST_LIBS)) \
                                 $$(call lib-jars,$$(TEST_LIBS))
	$$(call cmd,javac_test)
	$$(if $$($(1)_TEST_RESC),$$(call cmd,resc_test))
	@touch $$@

$$(OUT)/jar/adze-$(1).jar: MOD := $(1)
$$(OUT)/jar/adze-$(1).jar: $$(OUT)/stamp/$(1).classes
	$$(call cmd,jar)

.PHONY: test-$(1)
test-$(1): MOD := $(1)
test-$(1): $$(OUT)/stamp/$(1).test-classes
	$$(call cmd,junit)
endef

$(foreach m,$(MODULES),$(eval $(call module-rules,$(m))))

TEST_MODULES := $(strip $(foreach m,$(MODULES),$(if $(strip $($(m)_TEST_SRCS)),$(m))))
ALL_LIBS     := $(sort $(foreach m,$(MODULES),$(call mod-libs,$(m))))
FAT_LIBS     := $(filter-out $(STATIC_LIBS),$(ALL_LIBS))
DOC_LIBS     := $(ALL_LIBS)
FAT_DIR      := $(OUT)/fat
FAT_JAR      := $(OUT)/jar/adze-all.jar
DOC_SRC      := $(OUT)/doc-src
DOC_DIR      := $(OUT)/doc

# ---------------------------------------------------------------------------
# Top-level targets
# ---------------------------------------------------------------------------

.PHONY: all compile jar fat-jar test doc clean help

all: compile

compile: $(foreach m,$(MODULES),$(OUT)/stamp/$(m).classes)

jar: $(foreach m,$(MODULES),$(OUT)/jar/adze-$(m).jar)

fat-jar: $(FAT_JAR)

$(FAT_JAR): $(foreach m,$(MODULES),$(OUT)/stamp/$(m).classes) $(call lib-dirs,$(FAT_LIBS))
	$(call cmd,fat_stage)
	$(call cmd,fat_jar)

ifneq ($(TEST_MODULES),)
test: $(foreach m,$(TEST_MODULES),test-$(m))
else
test:
	$(call cmd,notest)
endif

doc: $(DOC_DIR)/index.html

$(DOC_DIR)/index.html: $(foreach m,$(MODULES),$($(m)_SRCS)) $(call lib-dirs,$(DOC_LIBS)) $(THIS_MAKEFILE)
	$(call cmd,doc_src)
	$(call cmd,javadoc)

clean:
	$(call cmd,clean)

lib/%/classes:
	@echo >&2 "*** Missing $@; run 'python3 dependencies.py' first."; exit 1

help:
	@echo 'Targets:'
	@echo '  compile    - Compile all modules (default)'
	@echo '  jar        - Build one modular jar per module in $(OUT)/jar'
	@echo '  fat-jar    - Build $(FAT_JAR) with runtime dependencies (class path only)'
	@echo '  test       - Compile and run patched-module JUnit tests ($(or $(TEST_MODULES),none found))'
	@echo '  test-<mod> - Run tests of a single module'
	@echo '  doc        - Generate javadoc in $(DOC_DIR)'
	@echo '  clean      - Remove build outputs under $(OUT)'
	@echo ''
	@echo 'Variables: V=1 COLOR JAVAC_FLAGS JAVADOC_FLAGS JUNIT_FLAGS TEST_JAVA_FLAGS JAVA_RELEASE MAIN_CLASS OUT'
