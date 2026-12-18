package club.doki7.adze.parse;

import club.doki7.adze.exc.LexicalError;
import club.doki7.adze.syntax.Token;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;


@DisplayName("Tokenizer Tests")
class TokenizerTest {
    @Test
    @DisplayName("Tokenizes declarations, binders, applications, and punctuation")
    void tokenizesOrdinaryExpression() throws LexicalError {
        String source = "Definition id {A : Type} (x : A) := fun y => id {A=A} y.";
        var tokens = tokenize(source);

        assertEquals(List.of(
            Token.Kind.KW_DEFINITION,
            Token.Kind.IDENT,
            Token.Kind.L_BRACE,
            Token.Kind.IDENT,
            Token.Kind.COLON,
            Token.Kind.UNIV,
            Token.Kind.R_BRACE,
            Token.Kind.L_PAREN,
            Token.Kind.IDENT,
            Token.Kind.COLON,
            Token.Kind.IDENT,
            Token.Kind.R_PAREN,
            Token.Kind.COLON_EQ,
            Token.Kind.KW_FUN,
            Token.Kind.IDENT,
            Token.Kind.D_ARROW,
            Token.Kind.IDENT,
            Token.Kind.L_BRACE,
            Token.Kind.IDENT,
            Token.Kind.EQUALS,
            Token.Kind.IDENT,
            Token.Kind.R_BRACE,
            Token.Kind.IDENT,
            Token.Kind.DOT,
            Token.Kind.EOI
        ), tokens.stream().map(Token::kind).toList());
        assertEquals(":=", tokens.get(12).lexeme());
        assertEquals("=>", tokens.get(15).lexeme());
        assertEquals("=", tokens.get(19).lexeme());
    }

    @Test
    @DisplayName("Distinguishes keywords from identifiers and scans hole names")
    void distinguishesKeywordsAndIdentifiers() throws LexicalError {
        var tokens = tokenize("Type TypeName forall forallx _ _x ? ?goal_2");

        assertEquals(List.of(
            Token.Kind.UNIV,
            Token.Kind.IDENT,
            Token.Kind.FORALL,
            Token.Kind.IDENT,
            Token.Kind.UNDERSCORE,
            Token.Kind.IDENT,
            Token.Kind.HOLE,
            Token.Kind.HOLE,
            Token.Kind.EOI
        ), tokens.stream().map(Token::kind).toList());
        assertEquals(List.of("Type", "TypeName", "forall", "forallx", "_", "_x", "?",
                             "?goal_2", "<EOI>"),
                     tokens.stream().map(Token::lexeme).toList());
    }

    @Test
    @DisplayName("Skips whitespace and comments while retaining source positions")
    void tracksLocationsAcrossWhitespaceAndComments() throws LexicalError {
        var tokens = tokenize("  alpha (* ignore\n comment *)\n  beta");

        assertEquals(Token.Kind.IDENT, tokens.getFirst().kind());
        assertEquals("alpha", tokens.getFirst().lexeme());
        assertEquals(1, tokens.get(0).loc().line());
        assertEquals(3, tokens.get(0).loc().column());

        assertEquals(Token.Kind.IDENT, tokens.get(1).kind());
        assertEquals("beta", tokens.get(1).lexeme());
        assertEquals(3, tokens.get(1).loc().line());
        assertEquals(3, tokens.get(1).loc().column());
        assertEquals(Token.Kind.EOI, tokens.getLast().kind());
    }

    private static List<Token> tokenize(String source) throws LexicalError {
        var tokens = new ArrayList<Token>();
        var context = ParseContext.of(source, "tokenizer.pl12");
        while (true) {
            var next = context.nextToken();
            tokens.add(next.first());
            context = next.second();
            if (next.first().kind() == Token.Kind.EOI) {
                return List.copyOf(tokens);
            }
        }
    }
}
