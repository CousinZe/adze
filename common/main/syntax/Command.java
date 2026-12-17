package club.doki7.adze.syntax;

import club.doki7.adze.ann.PreferFactory;
import club.doki7.adze.util.SourceLoc;
import kala.collection.immutable.ImmutableSeq;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.TestOnly;

/// ```bnf
/// command ::= axiom | check | eval | definition | inductive | import
/// ```
@PreferFactory({"axiom", "check", "eval", "definition", "inductive", "importCmd"})
public sealed interface Command extends Node {
    /// ```bnf
    /// axiom ::= "Axiom" identifier+ ":" expr "."
    /// ```
    record Axiom(ImmutableSeq<Token> names, Expr type, Token axiom, Token colon, Token dot)
        implements Command
    {
        public Axiom {
            assert axiom.kind() == Token.Kind.KW_AXIOM && colon.kind() == Token.Kind.COLON
                   && dot.kind() == Token.Kind.DOT;
        }

        @Override
        public SourceLoc loc() {
            return SourceLoc.span(axiom.loc(), dot.loc());
        }

        @Override
        public String toString() {
            StringBuilder sb = new StringBuilder();
            sb.append("Axiom ");
            for (int i = 0; i < names.size(); i++) {
                sb.append(names.get(i).lexeme());
                if (i != names.size() - 1) {
                    sb.append(' ');
                }
            }
            sb.append(" : ").append(type).append('.');
            return sb.toString();
        }
    }

    /// ```bnf
    /// check ::= "Check" expr "."
    /// ```
    record Check(Expr expr, Token check, Token dot) implements Command {
        public Check {
            assert check.kind() == Token.Kind.KW_CHECK && dot.kind() == Token.Kind.DOT;
        }

        @Override
        public SourceLoc loc() {
            return SourceLoc.span(check.loc(), dot.loc());
        }

        @Override
        public String toString() {
            return "Check " + expr + ".";
        }
    }

    /// ```bnf
    /// eval ::= "Eval" expr "."
    /// ```
    record Eval(Expr expr, Token eval, Token dot) implements Command {
        public Eval {
            assert eval.kind() == Token.Kind.KW_EVAL && dot.kind() == Token.Kind.DOT;
        }

        @Override
        public SourceLoc loc() {
            return SourceLoc.span(eval.loc(), dot.loc());
        }

        @Override
        public String toString() {
            return "Eval " + expr + ".";
        }
    }

    /// ```bnf
    /// definition ::= "Definition" identifier param* type-ann? ":=" expr "."
    /// ```
    record Definition(Token name, ImmutableSeq<ParamGroup> params, @Nullable Expr type, Expr body,
                      Token def, @Nullable Token colon, Token assign, Token dot)
        implements Command
    {
        public Definition {
            assert def.kind() == Token.Kind.KW_DEFINITION
                   && assign.kind() == Token.Kind.COLON_EQ && dot.kind() == Token.Kind.DOT;
        }

        @Override
        public SourceLoc loc() {
            return SourceLoc.span(def.loc(), dot.loc());
        }

        @Override
        public String toString() {
            StringBuilder sb = new StringBuilder();
            sb.append("Definition ").append(name.lexeme());
            for (ParamGroup param : params) {
                sb.append(' ').append(param);
            }
            if (type != null) {
                sb.append(" : ").append(type);
            }
            sb.append(" := ").append(body).append('.');
            return sb.toString();
        }
    }

    /// ```bnf
    /// inductive ::= "Inductive" identifier param* ":" expr (":=" constructor+)? "."
    /// ```
    record Inductive(Token name, ImmutableSeq<ParamGroup> params, Expr type,
                     @Nullable ImmutableSeq<Constructor> constructors,
                     Token inductive, Token colon, @Nullable Token assign, Token dot)
        implements Command
    {
        public Inductive {
            assert inductive.kind() == Token.Kind.KW_INDUCTIVE
                   && colon.kind() == Token.Kind.COLON && dot.kind() == Token.Kind.DOT;
        }

        @Override
        public SourceLoc loc() {
            return SourceLoc.span(inductive.loc(), dot.loc());
        }

        @Override
        public String toString() {
            StringBuilder sb = new StringBuilder();
            sb.append("Inductive ").append(name.lexeme());
            for (ParamGroup param : params) {
                sb.append(' ').append(param);
            }
            sb.append(" : ").append(type);
            if (constructors != null) {
                sb.append(" :=");
                for (Constructor constructor : constructors) {
                    sb.append(' ').append(constructor);
                }
            }
            sb.append('.');
            return sb.toString();
        }
    }

    /// ```bnf
    /// import ::= "Import" identifier "."
    /// ```
    record Import(Token name, Token importTok, Token dot) implements Command {
        public Import {
            assert importTok.kind() == Token.Kind.KW_IMPORT && dot.kind() == Token.Kind.DOT;
        }

        @Override
        public SourceLoc loc() {
            return SourceLoc.span(importTok.loc(), dot.loc());
        }

        @Override
        public String toString() {
            return "Import " + name.lexeme() + ".";
        }
    }

    static Command.Axiom axiom(ImmutableSeq<Token> names, Expr type,
                               Token axiom, Token colon, Token dot) {
        return new Axiom(names, type, axiom, colon, dot);
    }

    static Command.Check check(Expr expr, Token check, Token dot) {
        return new Check(expr, check, dot);
    }

    static Command.Eval eval(Expr expr, Token eval, Token dot) {
        return new Eval(expr, eval, dot);
    }

    static Command.Definition
    definition(Token name, ImmutableSeq<ParamGroup> params,
               @Nullable Expr type, Expr body,
               Token def, @Nullable Token colon, Token assign, Token dot) {
        return new Definition(name, params, type, body, def, colon, assign, dot);
    }

    static Command.Inductive
    inductive(Token name, ImmutableSeq<ParamGroup> params, Expr type,
              @Nullable ImmutableSeq<Constructor> constructors,
              Token inductive, Token colon, @Nullable Token assign, Token dot) {
        return new Inductive(name, params, type, constructors, inductive, colon, assign, dot);
    }

    static Command.Import importare(Token name, Token importTok, Token dot) {
        return new Import(name, importTok, dot);
    }

    @TestOnly
    static Command.Axiom axiom(ImmutableSeq<Token> names, Expr type) {
        return axiom(names, type, Token.sym(Token.Kind.KW_AXIOM), Token.sym(Token.Kind.COLON),
                     Token.sym(Token.Kind.DOT));
    }

    @TestOnly
    static Command.Check check(Expr expr) {
        return check(expr, Token.sym(Token.Kind.KW_CHECK), Token.sym(Token.Kind.DOT));
    }

    @TestOnly
    static Command.Eval eval(Expr expr) {
        return eval(expr, Token.sym(Token.Kind.KW_EVAL), Token.sym(Token.Kind.DOT));
    }

    @TestOnly
    static Command.Definition definition(Token name, ImmutableSeq<ParamGroup> params,
                                         @Nullable Expr type, Expr body) {
        return definition(name, params, type, body, Token.sym(Token.Kind.KW_DEFINITION), null,
                          Token.sym(Token.Kind.COLON_EQ), Token.sym(Token.Kind.DOT));
    }

    @TestOnly
    static Command.Inductive inductive(Token name, ImmutableSeq<ParamGroup> params, Expr type,
                                       @Nullable ImmutableSeq<Constructor> constructors) {
        return inductive(name, params, type, constructors, Token.sym(Token.Kind.KW_INDUCTIVE),
                         Token.sym(Token.Kind.COLON),
                         constructors == null ? null : Token.sym(Token.Kind.COLON_EQ),
                         Token.sym(Token.Kind.DOT));
    }

    @TestOnly
    static Command.Import importare(Token name) {
        return importare(name, Token.sym(Token.Kind.KW_IMPORT), Token.sym(Token.Kind.DOT));
    }
}
