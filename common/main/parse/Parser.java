package club.doki7.adze.parse;

import club.doki7.adze.exc.ParseError;
import club.doki7.adze.exc.SyntaxError;
import club.doki7.adze.syntax.*;
import club.doki7.adze.syntax.Token.Kind;
import club.doki7.adze.util.Pair;
import kala.collection.immutable.ImmutableSeq;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;


public final class Parser {
    /// Appends each complete command to `commands` in source order, leaving existing entries
    /// intact. Returns normally only at the end of input.
    ///
    /// @throws SyntaxError on the first syntax error, or if the input is nested too deeply.
    /// Previously appended commands remains.
    public static void parseProgram(ParseContext cx, List<Command> commands) throws SyntaxError {
        try {
            parseProgramImpl(cx, commands);
        } catch (StackOverflowError e) {
            throw tooDeep(cx);
        }
    }

    private static void parseProgramImpl(ParseContext cx, List<Command> commands)
        throws SyntaxError
    {
        while (true) {
            Pair<@Nullable Command, ParseContext> parsed = parseCommandImpl(cx);
            if (parsed.first() == null) {
                return;
            }
            commands.add(parsed.first());
            cx = parsed.second();
        }
    }

    /// Parses one complete command.
    ///
    /// @return The parsed command and the context after it. Command can be `null` if the end of
    /// input is reached.
    /// @throws SyntaxError on the first syntax error, or if the input is nested too deeply.
    public static Pair<@Nullable Command, ParseContext>
    parseCommand(ParseContext cx) throws SyntaxError {
        try {
            return parseCommandImpl(cx);
        } catch (StackOverflowError e) {
            throw tooDeep(cx);
        }
    }

    private static Pair<@Nullable Command, ParseContext>
    parseCommandImpl(ParseContext cx) throws SyntaxError {
        Pair<Token, ParseContext> start = cx.nextToken();
        Token keyword = start.first();
        cx = start.second();
        return switch (keyword.kind()) {
            case EOI -> Pair.of(null, cx);
            case KW_AXIOM -> {
                Pair<ImmutableSeq<Token>, ParseContext> names = parseNames(cx, false);
                Pair<Token, ParseContext> colon = expect(names.second(), Kind.COLON);
                Pair<Expr, ParseContext> type = parseExprImpl(colon.second());
                Pair<Token, ParseContext> dot = expect(type.second(), Kind.DOT);
                yield Pair.of(new Command.Axiom(names.first(), type.first(), keyword,
                                                colon.first(), dot.first()), dot.second());
            }
            case KW_CHECK, KW_EVAL -> {
                Pair<Expr, ParseContext> expr = parseExprImpl(cx);
                Pair<Token, ParseContext> dot = expect(expr.second(), Kind.DOT);
                Command command = keyword.kind() == Kind.KW_CHECK
                    ? new Command.Check(expr.first(), keyword, dot.first())
                    : new Command.Eval(expr.first(), keyword, dot.first());
                yield Pair.of(command, dot.second());
            }
            case KW_IMPORT -> {
                Pair<Token, ParseContext> name = expect(cx, Kind.IDENT);
                Pair<Token, ParseContext> dot = expect(name.second(), Kind.DOT);
                yield Pair.of(new Command.Import(name.first(), keyword, dot.first()), dot.second());
            }
            case KW_DEFINITION -> Pair.upcast(parseDefinition(cx, keyword));
            case KW_INDUCTIVE -> Pair.upcast(parseInductive(cx, keyword));
            default -> throw expected(keyword, "a command");
        };
    }

    /// Parse an expression.
    ///
    /// @return The parsed expression and the context after it.
    /// @throws SyntaxError on the first syntax error, or if the input is nested too deeply.
    public static Pair<Expr, ParseContext> parseExpr(ParseContext cx) throws SyntaxError {
        try {
            return parseExprImpl(cx);
        } catch (StackOverflowError e) {
            throw tooDeep(cx);
        }
    }

    private static Pair<Expr, ParseContext> parseExprImpl(ParseContext cx) throws SyntaxError {
        Pair<Expr, ParseContext> binder = parseBinder(cx);
        Pair<Token, ParseContext> colon = binder.second().nextToken();
        if (colon.first().kind() != Kind.COLON) {
            return binder;
        }
        Pair<Expr, ParseContext> type = parseExprImpl(colon.second());
        return Pair.of(new Expr.Ann(binder.first(), type.first(), colon.first()), type.second());
    }

    private static Pair<Command.Definition, ParseContext>
    parseDefinition(ParseContext cx, Token keyword) throws SyntaxError {
        Pair<Token, ParseContext> name = expect(cx, Kind.IDENT);
        Pair<ImmutableSeq<ParamGroup>, ParseContext> params = parseParams(name.second(), false);
        cx = params.second();
        @Nullable Token colon = null;
        @Nullable Expr type = null;
        Pair<Token, ParseContext> peek = cx.nextToken();
        if (peek.first().kind() == Kind.COLON) {
            colon = peek.first();
            Pair<Expr, ParseContext> annotation = parseExprImpl(peek.second());
            type = annotation.first();
            cx = annotation.second();
        }
        Pair<Token, ParseContext> assign = expect(cx, Kind.COLON_EQ);
        Pair<Expr, ParseContext> body = parseExprImpl(assign.second());
        Pair<Token, ParseContext> dot = expect(body.second(), Kind.DOT);
        return Pair.of(new Command.Definition(name.first(), params.first(), type, body.first(),
                                             keyword, colon, assign.first(), dot.first()),
                       dot.second());
    }

    private static Pair<Command.Inductive, ParseContext>
    parseInductive(ParseContext cx, Token keyword) throws SyntaxError {
        Pair<Token, ParseContext> name = expect(cx, Kind.IDENT);
        Pair<ImmutableSeq<ParamGroup>, ParseContext> params = parseParams(name.second(), false);
        Pair<Token, ParseContext> colon = expect(params.second(), Kind.COLON);
        Pair<Expr, ParseContext> type = parseExprImpl(colon.second());
        cx = type.second();
        @Nullable Token assign = null;
        @Nullable ImmutableSeq<Constructor> constructors = null;
        Pair<Token, ParseContext> peek = cx.nextToken();
        if (peek.first().kind() == Kind.COLON_EQ) {
            assign = peek.first();
            cx = peek.second();
            List<Constructor> items = new ArrayList<>();
            do {
                Pair<Token, ParseContext> bar = expect(cx, Kind.BAR);
                Pair<Token, ParseContext> head = expect(bar.second(), Kind.IDENT);
                Pair<ImmutableSeq<ParamGroup>, ParseContext> args =
                    parseParams(head.second(), false);
                Pair<Token, ParseContext> sep = expect(args.second(), Kind.COLON);
                Pair<Expr, ParseContext> result = parseExprImpl(sep.second());
                items.add(new Constructor(head.first(), args.first(), result.first(),
                                          bar.first(), sep.first()));
                cx = result.second();
            } while (cx.nextToken().first().kind() == Kind.BAR);
            constructors = ImmutableSeq.from(items);
        }
        Pair<Token, ParseContext> dot = expect(cx, Kind.DOT);
        return Pair.of(new Command.Inductive(name.first(), params.first(), type.first(),
                                            constructors, keyword, colon.first(), assign,
                                            dot.first()), dot.second());
    }

    private static Pair<Expr, ParseContext> parseBinder(ParseContext cx) throws SyntaxError {
        Pair<Token, ParseContext> start = cx.nextToken();
        Token token = start.first();
        if (token.kind() == Kind.KW_FUN || token.kind() == Kind.FORALL) {
            boolean fun = token.kind() == Kind.KW_FUN;
            Pair<ImmutableSeq<ParamGroup>, ParseContext> params = parseParams(start.second(), true);
            Pair<Token, ParseContext> sep =
                expect(params.second(), fun ? Kind.D_ARROW : Kind.COMMA);
            Pair<Expr, ParseContext> body = parseBinder(sep.second());
            Expr expr = fun ? new Expr.Fun(params.first(), body.first(), token, sep.first())
                            : new Expr.Pi(params.first(), body.first(), token, sep.first());
            return Pair.of(expr, body.second());
        }
        Pair<Expr, ParseContext> left = parseApp(cx);
        Pair<Token, ParseContext> arrow = left.second().nextToken();
        if (arrow.first().kind() != Kind.ARROW) {
            return left;
        }
        Pair<Expr, ParseContext> right = parseBinder(arrow.second());
        return Pair.of(new Expr.Arrow(left.first(), right.first(), arrow.first()), right.second());
    }

    private static Pair<Expr, ParseContext> parseApp(ParseContext cx) throws SyntaxError {
        Pair<Expr, ParseContext> head = parseTerm(cx);
        cx = head.second();
        List<Argument> args = new ArrayList<>();
        while (true) {
            Pair<Token, ParseContext> peek = cx.nextToken();
            switch (peek.first().kind()) {
                case IDENT, UNIV, HOLE, L_PAREN, KW_MATCH -> {
                    Pair<Expr, ParseContext> arg = parseTerm(cx);
                    args.add(new Argument.Explicit(arg.first()));
                    cx = arg.second();
                }
                case L_BRACE -> {
                    @Nullable NamedPrefix name = namedPrefix(peek.second());
                    Pair<Expr, ParseContext> arg =
                        parseExprImpl(name == null ? peek.second() : name.rest());
                    Pair<Token, ParseContext> end = expect(arg.second(), Kind.R_BRACE);
                    args.add(name == null
                        ? new Argument.Implicit(arg.first(), peek.first(), end.first())
                        : new Argument.NamedImplicit(name.ident(), arg.first(), peek.first(),
                                                     end.first(), name.eq()));
                    cx = end.second();
                }
                default -> {
                    return args.isEmpty() ? head
                        : Pair.of(new Expr.App(head.first(), ImmutableSeq.from(args)), cx);
                }
            }
        }
    }

    private static Pair<Expr, ParseContext> parseTerm(ParseContext cx) throws SyntaxError {
        Pair<Token, ParseContext> start = cx.nextToken();
        Token token = start.first();
        cx = start.second();
        return switch (token.kind()) {
            case IDENT -> Pair.of(new Expr.Var(token), cx);
            case UNIV -> Pair.of(new Expr.Univ(token), cx);
            case HOLE -> Pair.of(new Expr.Hole(token), cx);
            case L_PAREN -> {
                Pair<Expr, ParseContext> inner = parseExprImpl(cx);
                Pair<Token, ParseContext> end = expect(inner.second(), Kind.R_PAREN);
                yield Pair.of(new Expr.Paren(inner.first(), token, end.first()), end.second());
            }
            case KW_MATCH -> parseMatch(cx, token);
            default -> throw expected(token, "an expression");
        };
    }

    private static Pair<Expr, ParseContext> parseMatch(ParseContext cx, Token match)
        throws SyntaxError
    {
        Pair<Expr, ParseContext> scrutinee = parseExprImpl(cx);
        cx = scrutinee.second();
        @Nullable Token asBinder = null;
        @Nullable Token inMotif = null;
        List<Token> binders = new ArrayList<>();
        @Nullable Expr motive = null;
        @Nullable Token asTok = null;
        @Nullable Token inTok = null;
        @Nullable Token returnTok = null;
        Pair<Token, ParseContext> peek = cx.nextToken();
        if (peek.first().kind() == Kind.KW_AS) {
            asTok = peek.first();
            Pair<Token, ParseContext> name = peek.second().nextToken();
            if (!isBinderName(name.first())) {
                throw expected(name.first(), "a binder name");
            }
            asBinder = name.first();
            cx = name.second();
            peek = cx.nextToken();
        }
        if (peek.first().kind() == Kind.KW_IN) {
            inTok = peek.first();
            Pair<Token, ParseContext> head = expect(peek.second(), Kind.IDENT);
            inMotif = head.first();
            cx = head.second();
            peek = cx.nextToken();
            while (isBinderName(peek.first())) {
                binders.add(peek.first());
                cx = peek.second();
                peek = cx.nextToken();
            }
        }
        if (peek.first().kind() == Kind.KW_RETURN) {
            returnTok = peek.first();
            Pair<Expr, ParseContext> result = parseExprImpl(peek.second());
            motive = result.first();
            cx = result.second();
        }
        Pair<Token, ParseContext> with = expect(cx, Kind.KW_WITH);
        cx = with.second();
        List<MatchCase> cases = new ArrayList<>();
        while (true) {
            Pair<Token, ParseContext> bar = cx.nextToken();
            if (bar.first().kind() != Kind.BAR) {
                break;
            }
            Pair<Pattern, ParseContext> pattern = parsePattern(bar.second(), true);
            Pair<Token, ParseContext> arrow = expect(pattern.second(), Kind.D_ARROW);
            Pair<Expr, ParseContext> body = parseExprImpl(arrow.second());
            cases.add(new MatchCase(pattern.first(), body.first(), bar.first(), arrow.first()));
            cx = body.second();
        }
        Pair<Token, ParseContext> end = expect(cx, Kind.KW_END);
        return Pair.of(new Expr.Match(scrutinee.first(), asBinder, inMotif,
                                      ImmutableSeq.from(binders), motive, ImmutableSeq.from(cases),
                                      match, asTok, inTok, returnTok, with.first(), end.first()),
                       end.second());
    }

    /// An un-parenthesised explicit argument consumes only one pattern atom.
    private static Pair<Pattern, ParseContext> parsePattern(ParseContext cx, boolean allowArgs)
        throws SyntaxError
    {
        Pair<Token, ParseContext> start = cx.nextToken();
        Token token = start.first();
        cx = start.second();
        if (token.kind() == Kind.UNDERSCORE) {
            return Pair.of(new Pattern.Wildcard(token), cx);
        }
        if (token.kind() == Kind.L_PAREN) {
            Pair<Pattern, ParseContext> inner = parsePattern(cx, true);
            Pair<Token, ParseContext> end = expect(inner.second(), Kind.R_PAREN);
            return Pair.of(new Pattern.Paren(inner.first(), token, end.first()), end.second());
        }
        if (token.kind() != Kind.IDENT) {
            throw expected(token, "a pattern");
        }
        if (!allowArgs) {
            return Pair.of(new Pattern.Con(token, ImmutableSeq.empty()), cx);
        }
        List<PatArg> args = new ArrayList<>();
        while (true) {
            Pair<Token, ParseContext> peek = cx.nextToken();
            if (peek.first().kind() == Kind.L_BRACE) {
                @Nullable NamedPrefix name = namedPrefix(peek.second());
                Pair<Pattern, ParseContext> arg =
                    parsePattern(name == null ? peek.second() : name.rest(), true);
                Pair<Token, ParseContext> end = expect(arg.second(), Kind.R_BRACE);
                args.add(name == null
                    ? new PatArg.Implicit(arg.first(), peek.first(), end.first())
                    : new PatArg.NamedImplicit(name.ident(), arg.first(), peek.first(),
                                               end.first(), name.eq()));
                cx = end.second();
            } else if (isBinderName(peek.first()) || peek.first().kind() == Kind.L_PAREN) {
                Pair<Pattern, ParseContext> arg = parsePattern(cx, false);
                args.add(new PatArg.Explicit(arg.first()));
                cx = arg.second();
            } else {
                break;
            }
        }
        return Pair.of(new Pattern.Con(token, ImmutableSeq.from(args)), cx);
    }

    private record NamedPrefix(Token ident, Token eq, ParseContext rest) {}

    private static @Nullable NamedPrefix namedPrefix(ParseContext cx) throws SyntaxError {
        Pair<Token, ParseContext> name = cx.nextToken();
        if (name.first().kind() != Kind.IDENT) {
            return null;
        }
        Pair<Token, ParseContext> eq = name.second().nextToken();
        return eq.first().kind() == Kind.EQUALS
            ? new NamedPrefix(name.first(), eq.first(), eq.second()) : null;
    }

    private static Pair<ImmutableSeq<ParamGroup>, ParseContext>
    parseParams(ParseContext cx, boolean required) throws SyntaxError {
        List<ParamGroup> params = new ArrayList<>();
        Map<String, Token> seen = new HashMap<>();
        while (true) {
            Pair<Token, ParseContext> start = cx.nextToken();
            Token token = start.first();
            ParamGroup group;
            if (isBinderName(token)) {
                group = new ParamGroup(ImmutableSeq.of(token), null, null, null);
                cx = start.second();
            } else if (token.kind() == Kind.L_PAREN || token.kind() == Kind.L_BRACE) {
                Pair<ImmutableSeq<Token>, ParseContext> names = parseNames(start.second(), true);
                cx = names.second();
                Pair<Token, ParseContext> peek = cx.nextToken();
                @Nullable Token colon = null;
                @Nullable Expr type = null;
                if (peek.first().kind() == Kind.COLON) {
                    colon = peek.first();
                    Pair<Expr, ParseContext> annotation = parseExprImpl(peek.second());
                    type = annotation.first();
                    cx = annotation.second();
                }
                Kind close = token.kind() == Kind.L_PAREN ? Kind.R_PAREN : Kind.R_BRACE;
                Pair<Token, ParseContext> end = expect(cx, close);
                group = new ParamGroup(names.first(), type, colon, Pair.of(token, end.first()));
                cx = end.second();
            } else {
                if (required && params.isEmpty()) {
                    throw expected(token, "a parameter");
                }
                return Pair.of(ImmutableSeq.from(params), cx);
            }
            for (Token name : group.names()) {
                if (name.kind() == Kind.UNDERSCORE) {
                    continue;
                }
                Token previous = seen.putIfAbsent(name.lexeme(), name);
                if (previous != null) {
                    throw ParseError.make(name.loc(), "Duplicate parameter '%s'", name.lexeme())
                        .addTrace(previous.loc(), "First declared here");
                }
            }
            params.add(group);
        }
    }

    private static Pair<ImmutableSeq<Token>, ParseContext>
    parseNames(ParseContext cx, boolean allowWildcard) throws SyntaxError {
        List<Token> names = new ArrayList<>();
        while (true) {
            Pair<Token, ParseContext> next = cx.nextToken();
            Token token = next.first();
            if (token.kind() != Kind.IDENT && !(allowWildcard && token.kind() == Kind.UNDERSCORE)) {
                if (names.isEmpty()) {
                    throw expected(token, allowWildcard ? "a binder name" : "an identifier");
                }
                return Pair.of(ImmutableSeq.from(names), cx);
            }
            names.add(token);
            cx = next.second();
        }
    }

    private static boolean isBinderName(Token token) {
        return token.kind() == Kind.IDENT || token.kind() == Kind.UNDERSCORE;
    }

    private static Pair<Token, ParseContext> expect(ParseContext cx, Kind kind) throws SyntaxError {
        Pair<Token, ParseContext> next = cx.nextToken();
        if (next.first().kind() != kind) {
            throw expected(next.first(), describe(kind));
        }
        return next;
    }

    private static String describe(Kind kind) {
        return switch (kind) {
            case IDENT -> "an identifier";
            case HOLE -> "a hole";
            case L_PAREN -> "'('";
            case R_PAREN -> "')'";
            case L_BRACE -> "'{'";
            case R_BRACE -> "'}'";
            case BAR -> "'|'";
            case DOT -> "'.'";
            case COMMA -> "','";
            case COLON -> "':'";
            case COLON_EQ -> "':='";
            case EQUALS -> "'='";
            case ARROW -> "'->'";
            case D_ARROW -> "'=>'";
            case UNDERSCORE -> "'_'";
            case UNIV -> "'Type'";
            case FORALL -> "'forall'";
            case KW_FUN -> "'fun'";
            case KW_MATCH -> "'match'";
            case KW_AS -> "'as'";
            case KW_IN -> "'in'";
            case KW_RETURN -> "'return'";
            case KW_WITH -> "'with'";
            case KW_END -> "'end'";
            case KW_AXIOM -> "'Axiom'";
            case KW_CHECK -> "'Check'";
            case KW_EVAL -> "'Eval'";
            case KW_DEFINITION -> "'Definition'";
            case KW_INDUCTIVE -> "'Inductive'";
            case KW_IMPORT -> "'Import'";
            case EOI -> "end of input";
        };
    }

    private static ParseError tooDeep(ParseContext cx) throws SyntaxError {
        // The stack has unwound by now, so lexing one token for the location is safe.
        return ParseError.make(cx.nextToken().first().loc(), "Nesting is too deep to parse");
    }

    private static ParseError expected(Token got, String description) {
        return ParseError.make(got.loc(), "Expected %s, found '%s'", description, got.lexeme());
    }

    private Parser() {
        throw new AssertionError("No " + Parser.class.getCanonicalName() + " instances");
    }
}
