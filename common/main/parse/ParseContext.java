package club.doki7.adze.parse;

import club.doki7.adze.exc.LexicalError;
import club.doki7.adze.syntax.Token;
import club.doki7.adze.util.Pair;
import club.doki7.adze.util.SourceLoc;

/// Immutable lexer state used by {@link Parser}.
public record ParseContext(char[] buf, int pos, String file, int line, int col) {
    public static ParseContext of(String content, String file) {
        return new ParseContext(content.toCharArray(), 0, file, 1, 1);
    }

    public ParseContext clone(int pos1, int line1, int col1) {
        return new ParseContext(buf, pos1, file, line1, col1);
    }

    public Pair<Token, ParseContext> nextToken() throws LexicalError {
        return nextTokenImpl(this, pos, line, col);
    }

    public static boolean isIdentChar(char c) {
        return c == '_' || c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c >= '0' && c <= '9';
    }

    private static Pair<Token, ParseContext> nextTokenImpl(ParseContext ctx,
                                                           int pos, int line, int col)
        throws LexicalError
    {
        char[] buf = ctx.buf;
        while (pos < buf.length) {
            if (buf[pos] == '(' && pos + 1 < buf.length && buf[pos + 1] == '*') {
                ParseContext after = skipComment(ctx, pos, line, col);
                pos = after.pos;
                line = after.line;
                col = after.col;
                continue;
            }
            if (!Character.isWhitespace(buf[pos])) {
                break;
            }
            if (buf[pos] == '\n') {
                line++;
                col = 1;
            } else {
                col++;
            }
            pos++;
        }

        if (pos >= buf.length) {
            return Pair.of(Token.eoi(SourceLoc.of(ctx.file, pos + 1, line, col)),
                           ctx.clone(pos, line, col));
        }

        char c = buf[pos];
        if (Character.isDigit(c)) {
            throw LexicalError.make(SourceLoc.of(ctx.file, pos + 1, line, col),
                                    "Numeric literal not supported yet");
        }
        if (c == '"') {
            throw LexicalError.make(SourceLoc.of(ctx.file, pos + 1, line, col),
                                    "String literal not supported yet");
        }
        if (c == '?') {
            return nextHole(ctx, pos, line, col);
        }

        return switch (c) {
            case '(' -> symbol(ctx, Token.Kind.L_PAREN, "(", pos, line, col);
            case ')' -> symbol(ctx, Token.Kind.R_PAREN, ")", pos, line, col);
            case '{' -> symbol(ctx, Token.Kind.L_BRACE, "{", pos, line, col);
            case '}' -> symbol(ctx, Token.Kind.R_BRACE, "}", pos, line, col);
            case '|' -> symbol(ctx, Token.Kind.BAR, "|", pos, line, col);
            case '.' -> symbol(ctx, Token.Kind.DOT, ".", pos, line, col);
            case ',' -> symbol(ctx, Token.Kind.COMMA, ",", pos, line, col);
            case ':' -> (pos + 1 < buf.length && buf[pos + 1] == '=')
                ? symbol2(ctx, Token.Kind.COLON_EQ, ":=", pos, line, col)
                : symbol(ctx, Token.Kind.COLON, ":", pos, line, col);
            case '-' -> (pos + 1 < buf.length && buf[pos + 1] == '>')
                ? symbol2(ctx, Token.Kind.ARROW, "->", pos, line, col)
                : nextIdent(ctx, pos, line, col);
            case '=' -> (pos + 1 < buf.length && buf[pos + 1] == '>')
                ? symbol2(ctx, Token.Kind.D_ARROW, "=>", pos, line, col)
                : symbol(ctx, Token.Kind.EQUALS, "=", pos, line, col);
            default -> nextIdent(ctx, pos, line, col);
        };
    }

    private static Pair<Token, ParseContext> nextHole(ParseContext ctx,
                                                       int pos, int line, int col) {
        int start = pos++;
        col++;
        while (pos < ctx.buf.length && isIdentChar(ctx.buf[pos])) {
            pos++;
            col++;
        }
        String lexeme = new String(ctx.buf, start, pos - start);
        SourceLoc loc = SourceLoc.range(ctx.file, start + 1, line, col - (pos - start),
                                        pos + 1, line, col);
        return Pair.of(Token.hole(lexeme, loc), ctx.clone(pos, line, col));
    }

    private static Pair<Token, ParseContext> nextIdent(ParseContext ctx,
                                                        int pos, int line, int col)
        throws LexicalError
    {
        int start = pos;
        int startCol = col;
        while (pos < ctx.buf.length && isIdentChar(ctx.buf[pos])) {
            pos++;
            col++;
        }
        if (pos == start) {
            throw LexicalError.make(SourceLoc.of(ctx.file, pos + 1, line, col),
                                    "Unrecognised character '%c'", ctx.buf[pos]);
        }
        String lexeme = new String(ctx.buf, start, pos - start);
        SourceLoc loc = SourceLoc.range(ctx.file, start + 1, line, startCol,
                                        pos + 1, line, col);
        Token.Kind kind = Token.Kind.KEYWORDS_MAP.get(lexeme);
        if (kind != null) {
            return Pair.of(Token.sym(kind, lexeme, loc), ctx.clone(pos, line, col));
        }
        if (lexeme.equals("_")) {
            return Pair.of(Token.sym(Token.Kind.UNDERSCORE, lexeme, loc),
                           ctx.clone(pos, line, col));
        }
        return Pair.of(Token.ident(lexeme, loc), ctx.clone(pos, line, col));
    }

    private static Pair<Token, ParseContext> symbol(ParseContext ctx, Token.Kind kind,
                                                    String lexeme, int pos, int line, int col) {
        return Pair.of(Token.sym(kind, lexeme, SourceLoc.of(ctx.file, pos + 1, line, col)),
                       ctx.clone(pos + 1, line, col + 1));
    }

    private static Pair<Token, ParseContext> symbol2(ParseContext ctx, Token.Kind kind,
                                                     String lexeme, int pos, int line, int col) {
        return Pair.of(Token.sym(kind, lexeme,
                                 SourceLoc.range(ctx.file, pos + 1, line, col,
                                                 pos + 3, line, col + 2)),
                       ctx.clone(pos + 2, line, col + 2));
    }

    private static ParseContext skipComment(ParseContext ctx, int pos, int line, int col)
        throws LexicalError
    {
        int start = pos;
        int startLine = line;
        int startCol = col;
        pos += 2;
        col += 2;
        while (pos + 1 < ctx.buf.length) {
            if (ctx.buf[pos] == '*' && ctx.buf[pos + 1] == ')') {
                return ctx.clone(pos + 2, line, col + 2);
            }
            if (ctx.buf[pos] == '\n') {
                line++;
                col = 1;
            } else {
                col++;
            }
            pos++;
        }
        throw LexicalError.make(SourceLoc.of(ctx.file, start + 1, startLine, startCol),
                                "Unterminated comment");
    }
}
