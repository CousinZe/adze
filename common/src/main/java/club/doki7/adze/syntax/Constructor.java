package club.doki7.adze.syntax;

import club.doki7.adze.ann.PreferFactory;
import club.doki7.adze.util.SourceLoc;
import kala.collection.immutable.ImmutableSeq;
import org.jetbrains.annotations.TestOnly;

/// ```bnf
/// constructor ::= "|" identifier param* ":" expr
/// ```
@PreferFactory("of")
public record Constructor(Token name, ImmutableSeq<ParamGroup> params, Expr type,
                          Token bar, Token colon)
    implements Node
{
    public Constructor {
        assert bar.kind() == Token.Kind.BAR && colon.kind() == Token.Kind.COLON;
    }

    @Override
    public SourceLoc loc() {
        return SourceLoc.span(bar.loc(), type.loc());
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append("| ").append(name.lexeme());
        for (ParamGroup param : params) {
            sb.append(' ').append(param);
        }
        sb.append(" : ").append(type);
        return sb.toString();
    }

    public static Constructor of(Token name, ImmutableSeq<ParamGroup> params, Expr type,
                                 Token bar, Token colon) {
        return new Constructor(name, params, type, bar, colon);
    }

    @TestOnly
    public static Constructor of(Token name, ImmutableSeq<ParamGroup> params, Expr type) {
        return of(name, params, type, Token.sym(Token.Kind.BAR), Token.sym(Token.Kind.COLON));
    }
}
