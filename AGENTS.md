# AGENTS.md

## Project Overview & Philosophy

Adze ("Project-PL12") is a pedagogical dependently typed programming language (bidirectional kernel and elaborator) implemented in Java 25.

- Pedagogical clarity first: Keep data types and control flow close to the formal typing and reduction rules. Avoid premature abstractions or micro-optimisations that obscure the underlying calculus.
- Read `CONTRIBUTING.md` before writing or editing Java code: `CONTRIBUTING.md` is the authoritative source for code formatting, Do not drift from it.

## Repository Layout & Scope Boundaries

- `common/` (`club.doki7.adze.common`): Shared frontend and foundation — lexer/parser (`parse`), surface AST (`syntax`), exceptions/diagnostics (`exc`), invariant annotations (`ann`), and utilities (`util`).
- `ch01/`, `ch02/`, … (`club.doki7.adze.chXX`): Self-contained stage snapshots corresponding to chapters of the pedagogical progression. Each `chXX` module depends ONLY on `common` (never cross-depending on another `chYY` module) and implements a complete stage of the kernel (`core`) and elaborator (`elab`).
- `<mod>/src/main/resources/resc/<mod>/`: Formal grammar and ML algebraic datatype blueprints (e.g. `common/src/main/resources/resc/common/syntax.bnf`, `common/src/main/resources/resc/common/syntax.ml`, `ch01/src/main/resources/resc/ch01/ch01.ml`). When changing grammar productions or AST/`Term` shapes, keep these specification files synchronised, or explicitly flag the change to the user.
- `paper/` (`paper/dtlc.typ`, `paper/template.typ`): Companion Typst paper explaining the calculus and implementation. Consult it for design rationale if helpful, but do NOT modify `paper/` during code tasks unless explicitly requested.
- `tools/`: Standalone local developer/LLM utilities (`forwarder`, `deepseek-search`). Out of scope — do NOT modify or index unless explicitly asked.

## Build, Dependencies & Verification Workflow

### Toolchain & Dependencies

- Requirements:
  + JDK >= 25
  + Apache Maven
- Dependency management (`pom.xml`): Versions are managed in the root `pom.xml` (`<dependencyManagement>` and `<pluginManagement>`).
  + Never add or upgrade third-party dependencies in `pom.xml` without explicit user approval.

### Validation Cadence

- During editing: If JetBrains / IntelliJ IDEA MCP tools are connected, use IDE diagnostics to catch errors incrementally. Do not invoke `mvn` after every single edit.
- Upon completing edits: Use IntelliJ IDEA MCP `build_project` and `run_configuration` tool if available, and run `mvn test` (or `mvn -pl <mod> test`).

## Project Layout

- Standard Maven multi-module layout (keeping short module directory names `common`, `ch01`, `ch02` with `artifactId` `adze-<mod>`):
   + `common/src/main/java` and `common/src/test/java` — root package `club.doki7.adze`, `module-info.java` at `common/src/main/java/module-info.java`.
   + `chXX/src/main/java` and `chXX/src/test/java` — root package `club.doki7.adze.chXX`, `module-info.java` at `chXX/src/main/java/module-info.java`.
   + Main/test resources sit under `<mod>/src/main/resources/resc/<mod>/` and `<mod>/src/test/resources/resc/<mod>/`.
- When adding a new module (`chXX`) or changing module dependencies, keep in sync:
   + `<mod>/src/main/java/module-info.java`
   + `<mod>/pom.xml`
   + Root `pom.xml` (`<modules>` and `<dependencyManagement>`)

## Core Architectural Invariants

- Static factories (`@PreferFactory`): Always construct annotated types via their static factories (e.g. `Term.app`, `Term.id`, `Context.make`, `TypeError.make`) rather than `new`.
- Non-default `record` equality & `@ObjectIdentity`:
  + Core `Term` records override `equals` and `hashCode` to implement syntactic α-equivalence, deliberately ignoring binder variable names and `SourceLoc`.
  + `@ObjectIdentity` types (such as `Term.Id`) use reference identity (`==` and `IdentityMap`).
- Locally nameless & `@Closed` contract:
  + Bound variables (`Term.Bound`) use de Bruijn indices (`0` = innermost binder); local free variables (`Term.Local`) use fresh `Term.Id` instances; global constants (`Term.Const`) use string names.
  + Parameters/returns annotated `@Closed` must contain no dangling `Bound` indices (`@Closed(GLOBAL)` additionally forbids `Local` variables).
  + Under a `Binder` (`Lam` / `Pi`), mint a fresh `Term.Id`, `open` the body, extend a forked context, and `close` when rebuilding a binder.
- Kernel vs. Elaborator boundary: Clients and elaborators must register globals exclusively via `Checker.declare` and `Checker.define`, so every global type and body passes kernel checking.
- Immutable AST collections: Use `kala.collection.immutable.ImmutableSeq` for spine and AST child sequences.

## Git & Workspace Safety

- Before risky or destructive refactors, suggest creating a `git` backup, or create one via `git` with explicit user approval. Never backup by manually copying files.
