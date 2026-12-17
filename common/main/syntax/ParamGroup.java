package club.doki7.adze.syntax;

import club.doki7.adze.ann.PreferFactory;
import club.doki7.adze.util.ILocated;
import club.doki7.adze.util.Pair;
import club.doki7.adze.util.SourceLoc;
import kala.collection.immutable.ImmutableSeq;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.TestOnly;

/// ```bnf
/// param ::= "(" binder-name+ type-ann? ")"
///         | "{" binder-name+ type-ann? "}"
///         | binder-name
/// ```
@PreferFactory("of")
public record ParamGroup(ImmutableSeq<Token> names, @Nullable Expr type,
                         @Nullable Token colon, @Nullable Pair<Token, Token> delim)
    implements Node
{
    public ParamGroup {
        assert delim == null
               || (delim.first().kind() == Token.Kind.L_PAREN
                   && delim.second().kind() == Token.Kind.R_PAREN)
               || (delim.first().kind() == Token.Kind.L_BRACE
                   && delim.second().kind() == Token.Kind.R_BRACE);
    }

    public boolean isImplicit() {
        return delim != null && delim.first().kind() == Token.Kind.L_BRACE;
    }

    @Override
    public SourceLoc loc() {
        if (delim != null) {
            return SourceLoc.span(delim.first().loc(), delim.second().loc());
        }
        ILocated end = type != null ? type : names.getLast();
        return SourceLoc.span(names.getFirst().loc(), end.loc());
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        if (delim != null) {
            sb.append(delim.first().lexeme());
        }
        for (int i = 0; i < names.size(); i++) {
            sb.append(names.get(i).lexeme());
            if (i != names.size() - 1) {
                sb.append(' ');
            }
        }
        if (type != null) {
            sb.append(" : ").append(type);
        }
        if (delim != null) {
            sb.append(delim.second().lexeme());
        }
        return sb.toString();
    }

    public static ParamGroup of(ImmutableSeq<Token> names, @Nullable Expr type,
                                @Nullable Token colon, @Nullable Pair<Token, Token> delim) {
        return new ParamGroup(names, type, colon, delim);
    }

    @TestOnly
    public static ParamGroup of(Token name) {
        return of(ImmutableSeq.of(name), null, null, null);
    }

    @TestOnly
    public static ParamGroup of(Token name, Expr type) {
        return of(ImmutableSeq.of(name), type);
    }

    @TestOnly
    public static ParamGroup of(ImmutableSeq<Token> names, Expr type) {
        return of(names, type, Token.sym(Token.Kind.COLON),
                  Pair.of(Token.sym(Token.Kind.L_PAREN), Token.sym(Token.Kind.R_PAREN)));
    }
}
