package adze.ch01.elab;


import adze.ch01.core.Checker;
import adze.ch01.core.Context;
import adze.ch01.core.Term;
import adze.exc.TypeError;
import adze.syntax.Command;
import adze.syntax.Expr;
import adze.syntax.Token;
import org.jetbrains.annotations.Nullable;

import java.util.List;


/// Trivial bidirectional elaborator that does not accept any implicit parameters or arguments, and
//  does not perform any kind of type inference. All type checking is done by the type checker.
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

    public static Term check(Scope<?> scope, Context cx, Expr expr, Term type) throws TypeError {
        throw new UnsupportedOperationException("Not implemented yet");
    }

    private Elaborator() {
        throw new AssertionError("No " + Elaborator.class.getCanonicalName() + "instances");
    }
}
