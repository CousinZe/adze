package club.doki7.adze.syntax;

import club.doki7.adze.ann.PreferFactory;
import club.doki7.adze.util.SourceLoc;
import org.jetbrains.annotations.TestOnly;

/// ```bnf
/// arg ::= explicit-argument
///       | implicit-argument
///       | named-implicit-argument
/// ```
@PreferFactory({"explicit", "implicit", "namedImplicit"})
public sealed interface Argument extends Node {
    boolean isImplicit();

    Expr expr();

    /// ```bnf
    /// explicit-argument ::= term
    /// ```
    record Explicit(Expr expr) implements Argument {
        @Override
        public boolean isImplicit() {
            return false;
        }

        @Override
        public SourceLoc loc() {
            return expr.loc();
        }

        @Override
        public String toString() {
            return expr.toString();
        }
    }

    /// ```bnf
    /// implicit-argument ::= "{" expr "}"
    /// ```
    record Implicit(Expr expr,
                     Token lbrace,
                     Token rbrace) implements Argument {
        @Override
        public boolean isImplicit() {
            return true;
        }

        @Override
        public SourceLoc loc() {
            return SourceLoc.span(lbrace.loc(), rbrace.loc());
        }

        @Override
        public String toString() {
            return "{" + expr + "}";
        }
    }

    /// ```bnf
    /// named-implicit-argument ::= "{" identifier "=" expr "}"
    /// ```
    record NamedImplicit(Token name, Expr expr, Token lbrace, Token rbrace, Token eq)
        implements Argument
    {
        @Override
        public boolean isImplicit() {
            return true;
        }

        @Override
        public SourceLoc loc() {
            return SourceLoc.span(lbrace.loc(), rbrace.loc());
        }

        @Override
        public String toString() {
            return "{" + name.lexeme() + "=" + expr + "}";
        }
    }

    static Argument.Explicit explicit(Expr expr) {
        return new Explicit(expr);
    }

    static Argument.Implicit implicit(Expr expr, Token lbrace, Token rbrace) {
        return new Implicit(expr, lbrace, rbrace);
    }

    static Argument.NamedImplicit namedImplicit(Token name, Expr expr, Token lbrace, Token rbrace,
                                                Token eq) {
        return new NamedImplicit(name, expr, lbrace, rbrace, eq);
    }

    @TestOnly
    static Argument.Implicit implicit(Expr expr) {
        return implicit(expr, Token.sym(Token.Kind.L_BRACE), Token.sym(Token.Kind.R_BRACE));
    }

    @TestOnly
    static Argument.NamedImplicit namedImplicit(Token name, Expr expr) {
        return namedImplicit(name, expr, Token.sym(Token.Kind.L_BRACE),
                             Token.sym(Token.Kind.R_BRACE), Token.sym(Token.Kind.EQUALS));
    }
}
