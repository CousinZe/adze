package club.doki7.adze.syntax;

import club.doki7.adze.util.SourceLoc;

/// ```bnf
/// match-case ::= "|" pattern "=>" expr
/// ```
public record MatchCase(Pattern pattern, Expr body, Token bar, Token arrow) implements Node {
    public MatchCase {
        assert bar.kind() == Token.Kind.BAR && arrow.kind() == Token.Kind.D_ARROW;
    }

    @Override
    public SourceLoc loc() {
        return SourceLoc.span(bar.loc(), body.loc());
    }

    @Override
    public String toString() {
        return "| " + pattern + " => " + body;
    }
}
