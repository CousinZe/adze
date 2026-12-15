package club.doki7.adze.syntax;

import club.doki7.adze.ann.PreferFactory;
import club.doki7.adze.util.ILocated;
import club.doki7.adze.util.SourceLoc;
import org.jetbrains.annotations.NotNullByDefault;
import org.jetbrains.annotations.TestOnly;

import java.util.Map;
import java.util.Objects;


@PreferFactory({"ident", "hole", "sym", "eoi"})
public sealed interface Token extends ILocated permits Token.Simple {
    enum Kind {
        /// Identifier
        IDENT,
        /// Hole, `?` or `?name`
        HOLE,
        /// `(`
        L_PAREN,
        /// `)`
        R_PAREN,
        /// `{`
        L_BRACE,
        /// `}`
        R_BRACE,
        /// `|`
        BAR,
        /// `.`
        DOT,
        /// `,`
        COMMA,
        /// `:`
        COLON,
        /// `:=`
        COLON_EQ,
        /// `=`
        EQUALS,
        /// `->`
        ARROW,
        /// `=>`
        D_ARROW,
        /// `_`
        UNDERSCORE,
        /// `Type`
        UNIV,
        /// `forall`
        FORALL,
        /// `fun`
        KW_FUN,
        /// `match`
        KW_MATCH,
        /// `as`
        KW_AS,
        /// `in`
        KW_IN,
        /// `return`
        KW_RETURN,
        /// `with`
        KW_WITH,
        /// `end`
        KW_END,
        /// `Axiom`
        KW_AXIOM,
        /// `Check`
        KW_CHECK,
        /// `Eval`
        KW_EVAL,
        /// `Definition`
        KW_DEFINITION,
        /// `Inductive`
        KW_INDUCTIVE,
        /// `Import`
        KW_IMPORT,
        /// End Of Input
        EOI;

        public static final Map<String, Kind> KEYWORDS_MAP = Map.ofEntries(
            Map.entry("Type", UNIV),
            Map.entry("forall", FORALL),
            Map.entry("fun", KW_FUN),

            Map.entry("match", KW_MATCH),
            Map.entry("as", KW_AS),
            Map.entry("in", KW_IN),
            Map.entry("return", KW_RETURN),
            Map.entry("with", KW_WITH),
            Map.entry("end", KW_END),

            Map.entry("Axiom", KW_AXIOM),
            Map.entry("Check", KW_CHECK),
            Map.entry("Eval", KW_EVAL),
            Map.entry("Definition", KW_DEFINITION),
            Map.entry("Inductive", KW_INDUCTIVE),
            Map.entry("Import", KW_IMPORT)
        );
    }

    Kind kind();

    String lexeme();

    @Override
    SourceLoc loc();

    @Override
    String toString();

    record Simple(Kind kind, String lexeme, SourceLoc loc) implements Token {
        @Override
        public String toString() {
            return lexeme();
        }

        @Override
        public boolean equals(Object obj) {
            if (this == obj) return true;
            if (!(obj instanceof Simple(Kind kind1, String lexeme1, _))) return false;
            if (kind == Kind.IDENT || kind == Kind.HOLE) {
                return kind == kind1 && lexeme.equals(lexeme1);
            } else {
                return kind == kind1;
            }
        }

        @Override
        public int hashCode() {
            if (kind == Kind.IDENT || kind == Kind.HOLE) {
                return Objects.hash(Simple.class, kind, lexeme);
            } else {
                return Objects.hash(Simple.class, kind);
            }
        }
    }

    static Token ident(String lexeme, SourceLoc loc) {
        return new Simple(Kind.IDENT, lexeme, loc);
    }

    static Token hole(String lexeme, SourceLoc loc) {
        return new Simple(Kind.HOLE, lexeme, loc);
    }

    static Token sym(Kind kind, String lexeme, SourceLoc loc) {
        return new Simple(kind, lexeme, loc);
    }

    static Token eoi(SourceLoc loc) {
        return new Simple(Kind.EOI, "<EOI>", loc);
    }

    @TestOnly
    static Token ident(String lexeme) {
        return new Simple(Kind.IDENT, lexeme, SourceLoc.NIL);
    }

    @TestOnly
    static Token hole(String lexeme) {
        return new Simple(Kind.HOLE, lexeme, SourceLoc.NIL);
    }

    @TestOnly
    static Token sym(Kind kind) {
        return new Simple(kind, kind.toString(), SourceLoc.NIL);
    }

    @TestOnly
    static Token eoi() {
        return new Simple(Kind.EOI, "<EOI>", SourceLoc.NIL);
    }
}
