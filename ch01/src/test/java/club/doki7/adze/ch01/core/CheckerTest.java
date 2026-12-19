package club.doki7.adze.ch01.core;

import club.doki7.adze.exc.TypeError;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static club.doki7.adze.ch01.core.Term.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;


@DisplayName("Type checker test")
public class CheckerTest {
    @Nested
    @DisplayName("Definitional equality test")
    class DefEqTest {
        @Test
        @DisplayName("Definitional equality unfolds definitions and beta-redexes")
        void unfoldsAndReduces() {
            Context cx = context();

            assertEquals(Checker.DefEq.YES,
                         Checker.defEq(cx, app(ID, UNIV, UNIV), UNIV));
            assertEquals(Checker.DefEq.YES, Checker.defEq(cx, konst("id"), ID));
            assertEquals(Checker.DefEq.NO, Checker.defEq(cx, UNIV, ID));
        }

        @Test
        @DisplayName("Definitional equality supports alpha-equivalence and eta-expansion")
        void alphaAndEta() {
            Id f = id("f");
            Context cx = context().register(f, pi("x", UNIV, UNIV));

            Term renamed = lam("renamed", UNIV, bound(0));
            Term identity = lam("x", UNIV, bound(0));
            assertEquals(Checker.DefEq.YES, Checker.defEq(cx, renamed, identity));

            Term eta = lam("x", UNIV, app(local(f), bound(0)));
            assertEquals(Checker.DefEq.YES, Checker.defEq(cx, eta, local(f)));

            Term nonEta = lam("x", UNIV, app(local(f), bound(0), bound(0)));
            assertEquals(Checker.DefEq.NO, Checker.defEq(cx, nonEta, local(f)));
        }
    }

    @Nested
    @DisplayName("Reduction and substitution test")
    class ReduceTest {
        @Test
        @DisplayName("Opening and closing preserve nested bound indices")
        void openClosePreservesNestedIndices() {
            Term body = lam("y", bound(0), bound(1));
            Term.Lam binder = lam("x", UNIV, body);
            Id x = id("x");

            Term opened = Reduce.open(binder, x);
            assertEquals(lam("y", local(x), local(x)), opened);
            assertEquals(body, Reduce.close(opened, x));
        }

        @Test
        @DisplayName("Instantiation only substitutes the outermost binder")
        void instantiatesOutermostBinder() {
            Term.Lam binder = lam("x", UNIV, lam("y", bound(0), bound(1)));

            assertEquals(lam("y", UNIV, UNIV), Reduce.inst(binder, UNIV));
        }

        @Test
        @DisplayName("WHNF leaves neutral arguments unreduced while NF reduces them")
        void whnfAndNfHaveDifferentStrength() {
            Id f = id("f");
            Context cx = context().register(f, pi("x", UNIV, UNIV));
            Term redex = app(lam("x", UNIV, bound(0)), UNIV);
            Term term = app(local(f), redex);

            assertEquals(term, Reduce.whnf(cx, term));
            assertEquals(app(local(f), UNIV), Reduce.nf(cx, term));
        }

        @Test
        @DisplayName("WHNF and NF unfold global definitions and reduce beta-redexes")
        void unfoldsDefinitionsAndBetaRedexes() {
            Context cx = context();
            Term application = app(konst("id"), UNIV, UNIV);

            assertEquals(UNIV, Reduce.whnf(cx, application));
            assertEquals(UNIV, Reduce.nf(cx, application));
            assertEquals(ID, Reduce.nf(cx, konst("id")));
        }

        @Test
        @DisplayName("Built-in reducers fire only on fully applied eliminators")
        void reducesBuiltins() {
            Context cx = contextWithBuiltins();
            Term motive = lam("n", Builtins.NAT, UNIV);
            Term step = lam("n", Builtins.NAT, lam("ih", UNIV, UNIV));
            Term application = app(Builtins.NAT_ELIM, motive, UNIV, step, Builtins.ZERO);

            assertEquals(UNIV, Reduce.whnf(cx, application));
            assertEquals(UNIV, Reduce.nf(cx, application));

            Term partial = app(Builtins.NAT_ELIM, motive);
            assertEquals(partial, Reduce.whnf(cx, partial));
        }

        @Test
        @DisplayName("Eta contraction handles multiple arguments and variable capture")
        void etaContract() {
            Term f = konst("f");
            Term a = konst("a");

            assertEquals(f, Reduce.etaContract(lam("x", UNIV, app(f, bound(0)))));
            assertEquals(app(f, a),
                         Reduce.etaContract(lam("x", UNIV, app(f, a, bound(0)))));

            Term dependent = lam("x", UNIV, app(bound(0), bound(0)));
            assertEquals(dependent, Reduce.etaContract(dependent));
        }

        @Test
        @DisplayName("NF eta contracts after beta normalization")
        void nfEta() {
            Id f = id("f");
            Context cx = context().register(f, pi("x", UNIV, UNIV));
            Term term = app(lam("x", UNIV,
                                lam("y", UNIV, app(local(f), bound(0)))),
                            UNIV);

            assertEquals(local(f), Reduce.nfEta(cx, term));
        }

        @Test
        @DisplayName("Closed reduction rejects dangling bound variables")
        void rejectsDanglingBoundVariables() {
            Context cx = context();

            assertThrows(IllegalArgumentException.class, () -> Reduce.whnf(cx, bound(0)));
            assertThrows(IllegalArgumentException.class, () -> Reduce.nf(cx, bound(0)));
        }
    }

    @Nested
    @DisplayName("Inference and checking test")
    class InferCheckTest {
        @Test
        @DisplayName("Inference handles universes, binders, and applications")
        void infersOrdinaryTerms() throws TypeError {
            Context cx = context();

            assertEquals(UNIV, Checker.infer(cx, UNIV));
            assertEquals(ID_TYPE, Checker.infer(cx, ID));
            assertEquals(UNIV, Checker.infer(cx, ID_TYPE));
            assertEquals(UNIV, Checker.infer(cx, app(ID, UNIV, UNIV)));

            Checker.check(cx, ID, ID_TYPE);
        }

        @Test
        @DisplayName("Inference reports bad arguments and over-application")
        void rejectsBadApplications() {
            Context cx = context();

            assertThrows(TypeError.class, () -> Checker.infer(cx, app(ID, UNIV, K)));
            assertThrows(TypeError.class,
                         () -> Checker.infer(cx, app(ID, UNIV, UNIV, UNIV)));
            assertThrows(TypeError.class, () -> Checker.infer(cx, lam("x", K, bound(0))));
            assertThrows(TypeError.class, () -> Checker.check(cx, ID, UNIV));
        }

        @Test
        @DisplayName("Inference rejects unregistered constants")
        void rejectsUnregisteredConstants() {
            assertThrows(IllegalArgumentException.class,
                         () -> Checker.infer(context(), konst("missing")));
        }

        @Test
        @DisplayName("Declaration and definition validate globals before registration")
        void declaresAndDefinesGlobals() throws TypeError {
            Context cx = Context.make();

            Checker.declare(cx, "A", UNIV);
            assertEquals(UNIV, Checker.infer(cx, konst("A")));

            Checker.define(cx, "id", ID_TYPE, ID);
            assertEquals(ID_TYPE, Checker.infer(cx, konst("id")));
            assertEquals(Checker.DefEq.YES, Checker.defEq(cx, konst("id"), ID));

            assertThrows(TypeError.class, () -> Checker.declare(cx, "badType", ID));
            assertThrows(TypeError.class, () -> Checker.define(cx, "badValue", UNIV, ID));
            assertThrows(IllegalArgumentException.class, () -> Checker.declare(cx, "A", UNIV));
        }

        @Test
        @DisplayName("Inference checks built-in constructors and eliminators")
        void infersBuiltins() throws TypeError {
            Context cx = contextWithBuiltins();
            Term motive = lam("n", Builtins.NAT, UNIV);
            Term step = lam("n", Builtins.NAT, lam("ih", UNIV, UNIV));
            Term application = app(Builtins.NAT_ELIM, motive, UNIV, step, Builtins.ZERO);

            assertEquals(UNIV, Checker.infer(cx, Builtins.NAT));
            assertEquals(Builtins.NAT, Checker.infer(cx, Builtins.ZERO));
            assertEquals(Builtins.NAT, Checker.infer(cx, app(Builtins.SUC, Builtins.ZERO)));
            assertEquals(UNIV, Checker.infer(cx, application));
        }
    }

    static Context context() {
        return CONTEXT.fork();
    }

    static Context contextWithBuiltins() {
        Context cx = Context.make();
        Builtins.install(cx);
        return cx;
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

    private static final Context CONTEXT = Context.make()
        .register("K", K_TYPE, K)
        .register("id", ID_TYPE, ID)
        .register("Endo", ENDO_TYPE, ENDO);
}
