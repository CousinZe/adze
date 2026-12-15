package club.doki7.adze.syntax;

import club.doki7.adze.util.SourceLoc;
import kala.collection.immutable.ImmutableSeq;
import org.jetbrains.annotations.Nullable;

/// ```bnf
/// command ::= axiom | check | eval | definition | inductive | import
/// ```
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
}
