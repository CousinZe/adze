package club.doki7.adze.syntax;

import club.doki7.adze.util.SourceLoc;
import kala.collection.immutable.ImmutableSeq;

/// ```bnf
/// pat-arg ::= explicit-pattern-argument
///           | implicit-pattern-argument
///           | named-implicit-pattern-argument
/// ```
public sealed interface PatArg extends Node {
    boolean isImplicit();

    Pattern pattern();

    /// ```bnf
    /// explicit-pattern-argument ::= "_"
    ///                             | identifier
    ///                             | "(" pattern ")"
    /// ```
    record Explicit(Pattern pattern) implements PatArg {
        @Override
        public boolean isImplicit() {
            return false;
        }

        @Override
        public SourceLoc loc() {
            return pattern.loc();
        }

        @Override
        public String toString() {
            if (pattern instanceof Pattern.Con(_, ImmutableSeq<PatArg> args) && !args.isEmpty()) {
                return "(" + pattern + ")";
            }
            return pattern.toString();
        }
    }

    /// ```bnf
    /// implicit-pattern-argument ::= "{" pattern "}"
    /// ```
    record Implicit(Pattern pattern, Token lbrace, Token rbrace) implements PatArg {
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
            return "{" + pattern + "}";
        }
    }

    /// ```bnf
    /// named-implicit-pattern-argument ::= "{" identifier "=" pattern "}"
    /// ```
    record NamedImplicit(Token name, Pattern pattern, Token lbrace, Token rbrace, Token eq)
        implements PatArg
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
            return "{" + name.lexeme() + "=" + pattern + "}";
        }
    }
}
