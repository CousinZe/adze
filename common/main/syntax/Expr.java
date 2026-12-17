package club.doki7.adze.syntax;

import club.doki7.adze.ann.PreferFactory;
import club.doki7.adze.util.SourceLoc;
import kala.collection.immutable.ImmutableSeq;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.TestOnly;

/// ```bnf
/// expr   ::= binder type-ann?
/// binder ::= fun | pi | arrow
/// ```
@PreferFactory({"ann", "fun", "pi", "arrow", "app", "var", "univ", "hole", "paren", "match"})
public sealed interface Expr extends Node {
    /// ```bnf
    /// ann ::= binder ":" expr
    /// ```
    record Ann(Expr expr, Expr ann, Token colon) implements Expr {
        public Ann {
            assert colon.kind() == Token.Kind.COLON;
        }

        @Override
        public SourceLoc loc() {
            return SourceLoc.span(expr.loc(), ann.loc());
        }

        @Override
        public String toString() {
            String exprStr =
                (expr instanceof Var || expr instanceof Univ || expr instanceof Hole)
                ? expr.toString()
                : "(" + expr + ")";
            return exprStr + " : " + ann;
        }
    }

    /// ```bnf
    /// fun ::= "fun" param+ "=>" binder
    /// ```
    record Fun(ImmutableSeq<ParamGroup> params, Expr body, Token fun, Token arrow) implements Expr {
        public Fun {
            assert fun.kind() == Token.Kind.KW_FUN && arrow.kind() == Token.Kind.D_ARROW;
        }

        @Override
        public SourceLoc loc() {
            return SourceLoc.span(fun.loc(), body.loc());
        }

        @Override
        public String toString() {
            StringBuilder sb = new StringBuilder();
            sb.append("fun ");
            for (int i = 0; i < params.size(); i++) {
                sb.append(params.get(i));
                if (i != params.size() - 1) {
                    sb.append(' ');
                }
            }
            sb.append(" => ");
            if (body instanceof Fun
                || body instanceof Pi
                || body instanceof Arrow
                || body instanceof Ann) {
                sb.append("(").append(body).append(")");
            } else {
                sb.append(body);
            }
            return sb.toString();
        }
    }

    /// ```bnf
    /// pi ::= "forall" param+ "," binder
    /// ```
    record Pi(ImmutableSeq<ParamGroup> params, Expr body, Token forall, Token comma)
        implements Expr
    {
        public Pi {
            assert forall.kind() == Token.Kind.FORALL && comma.kind() == Token.Kind.COMMA;
        }

        @Override
        public SourceLoc loc() {
            return SourceLoc.span(forall.loc(), body.loc());
        }

        @Override
        public String toString() {
            StringBuilder sb = new StringBuilder();
            sb.append("forall ");
            for (int i = 0; i < params.size(); i++) {
                sb.append(params.get(i));
                if (i != params.size() - 1) {
                    sb.append(' ');
                }
            }
            sb.append(", ");
            if (body instanceof Fun
                || body instanceof Pi
                || body instanceof Arrow
                || body instanceof Ann) {
                sb.append("(").append(body).append(")");
            } else {
                sb.append(body);
            }
            return sb.toString();
        }
    }

    /// ```bnf
    /// arrow ::= app ("->" binder)?
    /// ```
    record Arrow(Expr from, Expr to, Token arrow) implements Expr {
        public Arrow {
            assert arrow.kind() == Token.Kind.ARROW;
        }

        @Override
        public SourceLoc loc() {
            return SourceLoc.span(from.loc(), to.loc());
        }

        @Override
        public String toString() {
            String fromStr =
                (from instanceof App
                 || from instanceof Fun
                 || from instanceof Pi
                 || from instanceof Arrow
                 || from instanceof Ann
                 || from instanceof Match)
                ? "(" + from + ")"
                : from.toString();
            return fromStr + " -> " + to;
        }
    }

    /// ```bnf
    /// app ::= term arg*
    /// ```
    record App(Expr func, ImmutableSeq<Argument> args) implements Expr {
        @Override
        public SourceLoc loc() {
            if (args.isEmpty()) {
                return func.loc();
            }
            return SourceLoc.span(func.loc(), args.getLast().loc());
        }

        @Override
        public String toString() {
            StringBuilder sb = new StringBuilder();
            if (func instanceof Fun
                || func instanceof Pi
                || func instanceof Arrow
                || func instanceof Ann
                || func instanceof Match) {
                sb.append("(").append(func).append(")");
            } else {
                sb.append(func);
            }

            sb.append(" ");

            for (int i = 0; i < args.size(); i++) {
                Argument arg = args.get(i);

                if (arg instanceof Argument.Explicit(Expr expr)) {
                    if (expr instanceof App
                        || expr instanceof Fun
                        || expr instanceof Pi
                        || expr instanceof Arrow
                        || expr instanceof Ann
                        || expr instanceof Match) {
                        sb.append("(").append(expr).append(")");
                    } else {
                        sb.append(expr);
                    }
                } else {
                    sb.append(arg);
                }

                if (i != args.size() - 1) {
                    sb.append(" ");
                }
            }

            return sb.toString();
        }
    }

    /// ```bnf
    /// var ::= identifier
    /// ```
    record Var(Token name) implements Expr {
        @Override
        public SourceLoc loc() {
            return name.loc();
        }

        @Override
        public String toString() {
            return name.lexeme();
        }
    }

    /// ```bnf
    /// univ ::= "Type"
    /// ```
    record Univ(Token univ) implements Expr {
        public Univ {
            assert univ.kind() == Token.Kind.UNIV;
        }

        @Override
        public SourceLoc loc() {
            return univ.loc();
        }

        @Override
        public String toString() {
            return "Type";
        }
    }

    /// ```bnf
    /// hole ::= "?[A-Za-z0-9_]*"
    /// ```
    record Hole(Token hole) implements Expr {
        public Hole {
            assert hole.kind() == Token.Kind.HOLE;
        }

        @Override
        public SourceLoc loc() {
            return hole.loc();
        }

        @Override
        public String toString() {
            return hole.lexeme();
        }
    }

    /// ```bnf
    /// paren ::= "(" expr ")"
    /// ```
    record Paren(Expr expr, Token lparen, Token rparen) implements Expr {
        @Override
        public SourceLoc loc() {
            return SourceLoc.span(lparen.loc(), rparen.loc());
        }

        @Override
        public String toString() {
            return "(" + expr + ")";
        }
    }

    /// ```bnf
    /// match ::= "match" expr as-clause? in-clause? return-clause? "with" match-case* "end"
    /// as-clause ::= "as" binder-name
    /// in-clause ::= "in" identifier binder-name*
    /// return-clause ::= "return" expr
    /// ```
    record Match(Expr scrutinee, @Nullable Token asBinder,
                 @Nullable Token inMotif, ImmutableSeq<Token> inBinders,
                 @Nullable Expr motive, ImmutableSeq<MatchCase> cases,
                 Token match, @Nullable Token asTok, @Nullable Token inTok,
                 @Nullable Token returnTok, Token with, Token end)
        implements Expr
    {
        public Match {
            assert match.kind() == Token.Kind.KW_MATCH && with.kind() == Token.Kind.KW_WITH
                   && end.kind() == Token.Kind.KW_END;
            assert asTok == null || asTok.kind() == Token.Kind.KW_AS;
            assert inTok == null || inTok.kind() == Token.Kind.KW_IN;
            assert returnTok == null || returnTok.kind() == Token.Kind.KW_RETURN;
        }

        @Override
        public SourceLoc loc() {
            return SourceLoc.span(match.loc(), end.loc());
        }

        @Override
        public String toString() {
            StringBuilder sb = new StringBuilder();
            sb.append("match ").append(scrutinee);
            if (asBinder != null) {
                sb.append(" as ").append(asBinder.lexeme());
            }
            if (inMotif != null) {
                sb.append(" in ").append(inMotif.lexeme());
                for (Token binder : inBinders) {
                    sb.append(' ').append(binder.lexeme());
                }
            }
            if (motive != null) {
                sb.append(" return ").append(motive);
            }
            sb.append(" with");
            for (MatchCase matchCase : cases) {
                sb.append(' ').append(matchCase);
            }
            sb.append(" end");
            return sb.toString();
        }
    }

    static Expr.Ann ann(Expr expr, Expr ann, Token colon) {
        return new Ann(expr, ann, colon);
    }

    static Expr.Fun fun(ImmutableSeq<ParamGroup> params, Expr body, Token fun, Token arrow) {
        return new Fun(params, body, fun, arrow);
    }

    static Expr.Pi pi(ImmutableSeq<ParamGroup> params, Expr body, Token forall, Token comma) {
        return new Pi(params, body, forall, comma);
    }

    static Expr.Arrow arrow(Expr from, Expr to, Token arrow) {
        return new Arrow(from, to, arrow);
    }

    static Expr.App app(Expr func, ImmutableSeq<Argument> args) {
        return new App(func, args);
    }

    static Expr.Var var(Token name) {
        return new Var(name);
    }

    static Expr.Univ univ(Token univ) {
        return new Univ(univ);
    }

    static Expr.Hole hole(Token hole) {
        return new Hole(hole);
    }

    static Expr.Paren paren(Expr expr, Token lparen, Token rparen) {
        return new Paren(expr, lparen, rparen);
    }

    static Expr.Match match(Expr scrutinee, @Nullable Token asBinder,
                            @Nullable Token inMotif, ImmutableSeq<Token> inBinders,
                            @Nullable Expr motive, ImmutableSeq<MatchCase> cases,
                            Token match, @Nullable Token asTok, @Nullable Token inTok,
                            @Nullable Token returnTok, Token with, Token end) {
        return new Match(scrutinee, asBinder, inMotif, inBinders, motive, cases,
                         match, asTok, inTok, returnTok, with, end);
    }

    @TestOnly
    static Expr.Ann ann(Expr expr, Expr ann) {
        return ann(expr, ann, Token.sym(Token.Kind.COLON));
    }

    @TestOnly
    static Expr.Fun fun(ImmutableSeq<ParamGroup> params, Expr body) {
        return fun(params, body, Token.sym(Token.Kind.KW_FUN), Token.sym(Token.Kind.D_ARROW));
    }

    @TestOnly
    static Expr.Fun fun(ParamGroup param, Expr body) {
        return fun(ImmutableSeq.of(param), body);
    }

    @TestOnly
    static Expr.Pi pi(ImmutableSeq<ParamGroup> params, Expr body) {
        return pi(params, body, Token.sym(Token.Kind.FORALL), Token.sym(Token.Kind.COMMA));
    }

    @TestOnly
    static Expr.Pi pi(ParamGroup param, Expr body) {
        return pi(ImmutableSeq.of(param), body);
    }

    @TestOnly
    static Expr.Arrow arrow(Expr from, Expr to) {
        return arrow(from, to, Token.sym(Token.Kind.ARROW));
    }

    @TestOnly
    static Expr.App app(Expr func, Argument arg) {
        return app(func, ImmutableSeq.of(arg));
    }

    @TestOnly
    static Expr.Var var(String name) {
        return var(Token.ident(name));
    }

    @TestOnly
    static Expr.Univ univ() {
        return univ(Token.sym(Token.Kind.UNIV));
    }

    @TestOnly
    static Expr.Hole hole(String name) {
        return hole(Token.hole("?" + name));
    }

    @TestOnly
    static Expr.Hole hole() {
        return hole(Token.hole("?"));
    }

    @TestOnly
    static Expr.Paren paren(Expr expr) {
        return paren(expr, Token.sym(Token.Kind.L_PAREN), Token.sym(Token.Kind.R_PAREN));
    }

    @TestOnly
    static Expr.Match match(Expr scrutinee, ImmutableSeq<MatchCase> cases) {
        return match(scrutinee, null, null, ImmutableSeq.empty(), null, cases,
                     Token.sym(Token.Kind.KW_MATCH), null, null, null,
                     Token.sym(Token.Kind.KW_WITH), Token.sym(Token.Kind.KW_END));
    }
}
