package club.doki7.adze.syntax;

import club.doki7.adze.ann.PreferFactory;
import club.doki7.adze.util.SourceLoc;
import kala.collection.immutable.ImmutableSeq;
import org.jetbrains.annotations.TestOnly;

/// ```bnf
/// pattern ::= con-pattern | wildcard-pattern | paren-pattern
/// ```
@PreferFactory({"con", "wildcard", "paren"})
public sealed interface Pattern extends Node {
    /// ```bnf
    /// con-pattern ::= identifier pat-arg*
    /// ```
    record Con(Token head, ImmutableSeq<PatArg> args) implements Pattern {
        @Override
        public SourceLoc loc() {
            if (args.isEmpty()) {
                return head.loc();
            }
            return SourceLoc.span(head.loc(), args.getLast().loc());
        }

        @Override
        public String toString() {
            StringBuilder sb = new StringBuilder();
            sb.append(head.lexeme());
            for (PatArg arg : args) {
                sb.append(' ').append(arg);
            }
            return sb.toString();
        }
    }

    /// ```bnf
    /// wildcard-pattern ::= "_"
    /// ```
    record Wildcard(Token underscore) implements Pattern {
        @Override
        public SourceLoc loc() {
            return underscore.loc();
        }

        @Override
        public String toString() {
            return "_";
        }
    }

    /// ```bnf
    /// paren-pattern ::= "(" pattern ")"
    /// ```
    record Paren(Pattern pattern, Token lparen, Token rparen) implements Pattern {
        @Override
        public SourceLoc loc() {
            return SourceLoc.span(lparen.loc(), rparen.loc());
        }

        @Override
        public String toString() {
            return "(" + pattern + ")";
        }
    }

    static Pattern.Con con(Token head, ImmutableSeq<PatArg> args) {
        return new Con(head, args);
    }

    static Pattern.Wildcard wildcard(Token underscore) {
        return new Wildcard(underscore);
    }

    static Pattern.Paren paren(Pattern pattern, Token lparen, Token rparen) {
        return new Paren(pattern, lparen, rparen);
    }

    @TestOnly
    static Pattern.Con con(Token head) {
        return con(head, ImmutableSeq.empty());
    }

    @TestOnly
    static Pattern.Con con(String head) {
        return con(Token.ident(head));
    }

    @TestOnly
    static Pattern.Wildcard wildcard() {
        return wildcard(Token.sym(Token.Kind.UNDERSCORE));
    }

    @TestOnly
    static Pattern.Paren paren(Pattern pattern) {
        return paren(pattern, Token.sym(Token.Kind.L_PAREN), Token.sym(Token.Kind.R_PAREN));
    }
}
