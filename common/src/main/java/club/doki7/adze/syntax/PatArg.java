package club.doki7.adze.syntax;

import club.doki7.adze.ann.PreferFactory;
import club.doki7.adze.util.SourceLoc;
import kala.collection.immutable.ImmutableSeq;
import org.jetbrains.annotations.TestOnly;


/// ```bnf
/// pat-arg ::= explicit-pattern-argument
///           | implicit-pattern-argument
///           | named-implicit-pattern-argument
/// ```
@PreferFactory({"explicit", "implicit", "namedImplicit"})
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

    static PatArg.Explicit explicit(Pattern pattern) {
        return new Explicit(pattern);
    }

    static PatArg.Implicit implicit(Pattern pattern, Token lbrace, Token rbrace) {
        return new Implicit(pattern, lbrace, rbrace);
    }

    static PatArg.NamedImplicit
    namedImplicit(Token name, Pattern pattern, Token lbrace, Token rbrace, Token eq) {
        return new NamedImplicit(name, pattern, lbrace, rbrace, eq);
    }

    @TestOnly
    static PatArg.Implicit implicit(Pattern pattern) {
        return implicit(pattern, Token.sym(Token.Kind.L_BRACE), Token.sym(Token.Kind.R_BRACE));
    }

    @TestOnly
    static PatArg.NamedImplicit namedImplicit(Token name, Pattern pattern) {
        return namedImplicit(name, pattern, Token.sym(Token.Kind.L_BRACE),
                             Token.sym(Token.Kind.R_BRACE), Token.sym(Token.Kind.EQUALS));
    }
}
