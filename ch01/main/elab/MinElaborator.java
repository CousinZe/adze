package club.doki7.adze.ch01.elab;


import club.doki7.adze.ch01.core.Context;
import club.doki7.adze.ch01.core.Term;
import club.doki7.adze.syntax.Command;
import club.doki7.adze.syntax.Expr;


/// Trivial bidirectional elaborator that does not accept any implicit parameters or arguments, and
//  does not perform any kind of type inference. All type checking is done by the type checker.
public final class MinElaborator {
    public static Term.NamedVar elaborate(Scope.Root root, Context cx, Command.Axiom axiom) {
        throw new UnsupportedOperationException("Not implemented yet");
    }

    public static Term elaborate(Scope<?> scope, Context cx, Expr expr) {
        throw new UnsupportedOperationException("Not implemented yet");
    }

    private MinElaborator() {
        throw new AssertionError("No " + MinElaborator.class.getCanonicalName() + "instances");
    }
}
