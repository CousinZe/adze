package club.doki7.adze.syntax;

import club.doki7.adze.ann.PreferFactory;
import club.doki7.adze.util.SourceLoc;
import org.jetbrains.annotations.TestOnly;

/// ```bnf
/// match-case ::= "|" pattern "=>" expr
/// ```
@PreferFactory("of")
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

    public static MatchCase of(Pattern pattern, Expr body, Token bar, Token arrow) {
        return new MatchCase(pattern, body, bar, arrow);
    }

    @TestOnly
    public static MatchCase of(Pattern pattern, Expr body) {
        return of(pattern, body, Token.sym(Token.Kind.BAR), Token.sym(Token.Kind.D_ARROW));
    }
}
