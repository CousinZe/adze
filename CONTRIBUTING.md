# Contributing Guidelines

## Code styles

### Common rules

- 100 columns line width limit, 4 spaces for indentation, no tabs. Documentational files (.md, .typ) don't have to follow this rule.
- Enable `@NotNullByDefault` for packages (see `package-info.java` in each package); only annotate types that can be null with `@Nullable`, and place the annotation before the type.
- Prefer modern Java features like `record`, `sealed interface`, and `switch` expressions.
- Prefer static factories over `new` and constructors, and use `@PreferFactory` annotation.
- No `var` in production code; tolerated in test code.
- Don't write obvious tautology tests. Tests should only cover computational, sorting, or state transition logic.

### Class field sorting

- public > internal > protected > private
- locally-defined > inherited (@Override)
- production code > test only (@TestOnly)
- non-static > static

### Function parameter sorting

- context > input
- important > less important > trivia
- Function after data it operates on (tail lambda style)

### Indentation and alignment

- Single-line declarations: Use K&R style, with `{` at the end of the line.
- Multi-line declarations (for `record`, constructors, methods, `permits`/`extends` clauses):
  + The first parameter should be placed immediately after `(`, and subsequent parameters should be aligned with the first parameter.
  + The closing `)` should be placed at the end of the last parameter line, and the opening `{` should be on a new line, aligned with the start of the declaration.
- Multi-line calls: The first argument should be placed immediately after `(`, and subsequent arguments should be aligned with the first argument.
- Chained calls: Place `.` at the beginning of a new line, indented 4 spaces relative to the starting line.
- Multi-line binary expressions: operator should be placed at the beginning of a new line, aligned with the first operand.

### Line Endings
- Use LF (`\n`) as the line ending character.
- In practice one usually doesn't have to worry too much about this, as long as Git's `core.autocrlf` is set to `true` (Checkout CRLF, Commit LF) or `input` (Checkout as-is, Commit LF). Check with `git config core.autocrlf`, and set with `git config core.autocrlf true` (or `input`).

### Comments and Documentation

- Language: British English
- Syntax: JavaDoc, Markdown style (`///`), but Java entity links still use `{@link ...}` syntax.

### Git operations

- Do not use `/` in branch names, except for Gitblit ticket branches (`ticket/<id>`), as it can cause very annoying issues. If hierarchical naming is necessary otherwise, use `_` instead.
- Never create a file or directory named `ticket` in the repository root, to avoid path/ref ambiguity with `ticket/<id>` branch names in Git commands.
