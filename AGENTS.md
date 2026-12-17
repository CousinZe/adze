# AGENTS.md

## Project Overview & Philosophy

Adze ("Project-PL12") is a pedagogical dependently typed programming language (bidirectional kernel and elaborator) implemented in Java 25.

- Pedagogical clarity first: Keep data types and control flow close to the formal typing and reduction rules. Avoid premature abstractions or micro-optimisations that obscure the underlying calculus.
- Read `CONTRIBUTING.md` before writing or editing Java code: `CONTRIBUTING.md` is the authoritative source for code formatting, Do not drift from it.

## Repository Layout & Scope Boundaries

- `common/` (`club.doki7.adze.common`): Shared frontend and foundation — lexer/parser (`parse`), surface AST (`syntax`), exceptions/diagnostics (`exc`), invariant annotations (`ann`), and utilities (`util`).
- `ch01/`, `ch02/`, … (`club.doki7.adze.chXX`): Self-contained stage snapshots corresponding to chapters of the pedagogical progression. Each `chXX` module depends ONLY on `common` (never cross-depending on another `chYY` module) and implements a complete stage of the kernel (`core`) and elaborator (`elab`).
- `<mod>/resc/`: Formal grammar and ML algebraic datatype blueprints (e.g. `common/resc/syntax.bnf`, `common/resc/syntax.ml`, `ch01/resc/ch01.ml`). When changing grammar productions or AST/`Term` shapes, keep these specification files synchronised, or explicitly flag the change to the user.
- `paper/` (`paper/dtlc.typ`, `paper/template.typ`): Companion Typst paper explaining the calculus and implementation. Consult it for design rationale if helpful, but do NOT modify `paper/` during code tasks unless explicitly requested.
- `tools/`: Standalone local developer/LLM utilities (`forwarder`, `deepseek-search`). Out of scope — do NOT modify or index unless explicitly asked.

## Build, Dependencies & Verification Workflow

### Toolchain & Dependencies

- Requirements:
  + JDK >= 25
  + Python >= 3.10+
  + GNU Make >= 3.81
  + POSIX-compliant shell with coreutils
- Dependency management (`dependencies.py`): Run `python3 dependencies.py` to resolve Maven artifacts into `lib/<name>/` and regenerate `.idea/libraries/<name>.xml`.
  + Never hand-edit `.idea/libraries/*.xml`.
  + Never add or upgrade third-party dependencies in `dependencies.py` without explicit user approval.

### Validation Cadence

- During editing: If JetBrains / IntelliJ IDEA MCP tools are connected, use IDE diagnostics to catch errors incrementally. Do not invoke `javac` or `make` after every single edit.
- Upon completing edits: Use Intellij IDEA MCP `build_project` and `run_configuration` tool if available, and run `make compile && make test` (or `make test-<mod>`).
- Javadoc validation: After substantial edits to `///` documentation comments, run `make doc`.
- Windows CLI note: `Makefile` recipes assume a POSIX shell (`set -e`, `rm`, `cp`, `sed`). On Windows, invoke `make` under Git Bash / MSYS2 rather than bare `cmd`.

## Project Layout

- IntelliJ `packagePrefix` source layout (no `src/main/java/...` nesting):
   + `common/main` and `common/test` carry `packagePrefix="club.doki7.adze"` — e.g. `common/main/parse/Parser.java` declares `package club.doki7.adze.parse;`.
   + `chXX/main` and `chXX/test` carry `packagePrefix="club.doki7.adze.chXX"` — e.g. `ch01/main/core/Checker.java` declares `package club.doki7.adze.ch01.core;`.
   + `module-info.java` sits directly at `<mod>/main/module-info.java`.
- Patched-module JUnit 6 & JPMS reflection (`--add-opens` / `--add-reads`):
   + Tests in `<mod>/test` have no `module-info.java`; they compile and execute inside the target module via `--patch-module` with `-ea` enabled (assertions actively guard structural AST invariants) and `--fail-if-no-tests`.
   + `Makefile` auto-discovers test packages and injects `--add-opens` / `--add-reads` dynamically, whereas `.idea/runConfigurations/<mod>_tests.xml` hardcodes `VM_PARAMETERS`.
   + Whenever you add tests in a new package or introduce `@ParameterizedTest`, update `.idea/runConfigurations/<mod>_tests.xml` to include `--add-opens` and `--add-reads` flags.
- 4-way sync when adding a new module (`chXX`) or changing module dependencies:
   + `<mod>/main/module-info.java`
   + `.idea/modules/<mod>.iml` (and register new modules in `.idea/modules.xml`)
   + `Makefile` (`MODULES`, `<mod>_JMOD`, `<mod>_PKG`, `<mod>_DEPS`, `<mod>_LIBS`)
   + `.idea/runConfigurations/<mod>_tests.xml`

## Core Architectural Invariants

- Static factories (`@PreferFactory`): Always construct annotated types via their static factories (e.g. `Term.app`, `Term.localId`, `Context.make`, `TypeError.make`) rather than `new`.
- Non-default `record` equality & `@ObjectIdentity`:
  + Core `Term` records override `equals` and `hashCode` to implement syntactic α-equivalence, deliberately ignoring binder variable names and `SourceLoc`.
  + `@ObjectIdentity` types (such as `Term.LocalId`) use reference identity (`==` and `IdentityMap`).
- Locally nameless & `@Closed` contract:
  + Bound variables (`Term.Bound`) use de Bruijn indices (`0` = innermost binder); local free variables (`Term.Local`) use fresh `Term.LocalId` instances; global constants (`Term.Const`) use string names.
  + Parameters/returns annotated `@Closed` must contain no dangling `Bound` indices (`@Closed(GLOBAL)` additionally forbids `Local` variables).
  + Under a `Binder` (`Lam` / `Pi`), mint a fresh `Term.localId`, `open` the body, extend a forked context, and `close` when rebuilding a binder.
- Kernel vs. Elaborator boundary: Clients and elaborators must register globals exclusively via `Checker.declare` and `Checker.define`, so every global type and body passes kernel checking.
- Immutable AST collections: Use `kala.collection.immutable.ImmutableSeq` for spine and AST child sequences.

## Git & Workspace Safety

- Before risky or destructive refactors, suggest creating a `git` backup, or create one via `git` with explicit user approval. Never backup by manually copying files.
