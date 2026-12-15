package club.doki7.adze.syntax;

import club.doki7.adze.util.SourceLoc;

/// ```bnf
/// arg ::= explicit-argument
///       | implicit-argument
///       | named-implicit-argument
/// ```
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
}
