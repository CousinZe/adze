package adze.ch01.elab;


import adze.ann.Closed;
import adze.ch01.core.Checker;
import adze.ch01.core.Context;
import adze.ch01.core.Reduce;
import adze.ch01.core.Term;
import adze.exc.TypeError;
import adze.syntax.*;
import kala.collection.immutable.ImmutableSeq;
import org.jetbrains.annotations.Nullable;


/// Trivial bidirectional elaborator that does not accept any implicit parameters or arguments, and
/// does not perform any kind of type inference. All type checking is done by the type checker.
public final class Elaborator {
    public static void elaborate(Scope.Root root, Context cx, Command.Axiom axiom)
        throws TypeError
    {
        Term type = check(root.enter("Axiom type"), cx.fork(), axiom.type(), Term.UNIV);
        for (Token name : axiom.names()) {
            @Nullable Term.Const entry = root.lookupLocal(name.lexeme());
            if (entry != null) {
                throw TypeError.make(name.loc(), "Axiom already declared: " + name.lexeme())
                    .addTrace(entry.loc(), "Previously declared here");
            }

            root.insert(name.lexeme(), Term.konst(name.lexeme(), name.loc()));
            Checker.declare(cx, name.lexeme(), type);
        }
    }

    public static void elaborate(Scope.Root root, Context cx, Command.Definition def)
        throws TypeError
    {

    }

    public static Term elaborate(Scope<?> scope, Context cx, Expr expr) {
        throw new UnsupportedOperationException("Not implemented yet");
    }

    public record InferResult(@Closed Term type, @Closed Term value) {
        public static InferResult from(@Closed Term type, Term value) {
            return new InferResult(type, value);
        }
    }

    public static InferResult infer(Scope<?> scope, Context cx, Expr expr) throws TypeError {
        while (expr instanceof Expr.Paren(Expr expr1, _, _)) {
            expr = expr1;
        }

        return switch (expr) {
            case Expr.Var(Token name) -> {
                @Nullable Term.NamedVar<?> namedVar = scope.lookup(name.lexeme());
                if (namedVar == null) {
                    throw TypeError.make(name.loc(),
                                         "Variable used before definition: " + name.lexeme());
                }

                @Nullable Context.Entry entry = cx.lookup(namedVar);
                if (entry != null) {
                    yield InferResult.from(entry.type(), namedVar.updateLoc(name.loc()));
                }

                yield InferResult.from(cx.expectBuiltin(name.lexeme()).type(),
                                       namedVar.updateLoc(name.loc()));
            }
            case Expr.Ann(Expr expr1, Expr ann, _) -> {
                Term type = check(scope, cx, ann, Term.UNIV);
                Term value = check(scope, cx, expr1, type);
                yield InferResult.from(type, value);
            }
            case Expr.Arrow(Expr from, Expr to, _) -> {
                Term fromType = check(scope, cx, from, Term.UNIV);
                Term toType = check(scope, cx, to, Term.UNIV);
                yield InferResult.from(Term.UNIV, Term.pi("_", fromType, toType, expr.loc()));
            }
            case Expr.Pi(ImmutableSeq<ParamGroup> params, Expr body, _, _) -> {
                throw new UnsupportedOperationException();
            }
            case Expr.Fun(ImmutableSeq<ParamGroup> params, Expr body, _, _) -> {
                throw new UnsupportedOperationException();
            }
            case Expr.App(Expr func, ImmutableSeq<Argument> args) -> {
                throw new UnsupportedOperationException();
            }
            case Expr.Univ(Token univ) -> InferResult.from(Term.UNIV, Term.univ(univ.loc()));
            case Expr.Hole _ -> throw TypeError.make(expr.loc(), "Hole not supported");
            case Expr.Match _ -> throw TypeError.make(expr.loc(), "Match not supported");
            case Expr.Paren _ -> throw new AssertionError();
        };
    }

    public static Term check(Scope<?> scope, Context cx, Expr expr, Term expected)
        throws TypeError
    {
        InferResult result = infer(scope, cx, expr);
        if (Checker.defEq(cx, result.type(), expected) != Checker.DefEq.YES) {
            throw TypeError.make(expr.loc(),
                                 "Type mismatch: expected " + expected + ", got " + result.type());
        }
        return result.value();
    }

    private Elaborator() {
        throw new AssertionError("No " + Elaborator.class.getCanonicalName() + "instances");
    }
}
