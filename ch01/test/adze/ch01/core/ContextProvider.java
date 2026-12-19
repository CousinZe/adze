package adze.ch01.core;

import static adze.ch01.core.Term.UNIV;
import static adze.ch01.core.Term.app;
import static adze.ch01.core.Term.bound;
import static adze.ch01.core.Term.lam;
import static adze.ch01.core.Term.pi;


/// Shared fixture contexts and term builders for core tests.
final class ContextProvider {
    static Context context() {
        return Context.make()
            .register("A", UNIV)
            .register("K", K_TYPE, K)
            .register("id", ID_TYPE, ID)
            .register("Endo", ENDO_TYPE, ENDO);
    }

    static Context contextWithBuiltins() {
        Context cx = Context.make();
        Builtins.install(cx);
        return cx;
    }

    static Term nat(int n) {
        Term result = Builtins.ZERO;
        for (int i = 0; i < n; i++) {
            result = app(Builtins.SUC, result);
        }
        return result;
    }

    static Term add(Term m, Term n) {
        Term motive = lam("_", Builtins.NAT, Builtins.NAT);
        Term step = lam("_", Builtins.NAT, lam("ih", Builtins.NAT, app(Builtins.SUC, bound(0))));
        return app(Builtins.NAT_ELIM, motive, n, step, m);
    }

    static Term vecLenMotive(Term a) {
        return lam("_", Builtins.NAT, lam("_", app(Builtins.VEC, a, bound(0)), Builtins.NAT));
    }

    static Term vecLenStep(Term a) {
        return lam("_", Builtins.NAT,
                   lam("_", app(Builtins.VEC, a, bound(0)),
                       lam("_", a,
                           lam("ih", Builtins.NAT, app(Builtins.SUC, bound(0))))));
    }

    static Term vlen(Term a, Term n, Term xs) {
        return app(Builtins.VEC_ELIM, a, vecLenMotive(a), Builtins.ZERO,
                   vecLenStep(a), n, xs);
    }

    // K combinator: λ(A B : Type). λ(x : A). λ(y : B). x
    static final Term K =
        lam("A", UNIV, lam("B", UNIV, lam("x", bound(1), lam("y", bound(1), bound(1)))));
    // Type of K combinator: ∀(A B : Type). A -> B -> A
    static final Term K_TYPE =
        pi("A", UNIV, pi("B", UNIV, pi("x", bound(1), pi("y", bound(1), bound(3)))));
    // Identity: λ(A : Type). λ(x : A). x
    static final Term ID = lam("A", UNIV, lam("x", bound(0), bound(0)));
    // Type of identity: ∀(A : Type). A -> A
    static final Term ID_TYPE = pi("A", UNIV, pi("x", bound(0), bound(1)));

    // Endo: λ(A : Type). A -> A
    static final Term ENDO = lam("A", UNIV, pi("x", bound(0), bound(1)));
    // Type of Endo: ∀(A : Type). Type
    static final Term ENDO_TYPE = pi("A", UNIV, UNIV);

    private ContextProvider() {
        throw new AssertionError("No " + ContextProvider.class.getCanonicalName() + " instances");
    }
}
