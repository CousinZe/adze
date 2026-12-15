package club.doki7.adze.syntax;

import club.doki7.adze.util.SourceLoc;
import kala.collection.immutable.ImmutableSeq;

/// ```bnf
/// pattern ::= con-pattern | wildcard-pattern | paren-pattern
/// ```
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
}
