package adze.ch01.core;

import adze.exc.TypeError;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static adze.ch01.core.ContextProvider.*;
import static adze.ch01.core.Term.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;


@DisplayName("Type checker test")
public class CheckerTest {
    @Nested
    @DisplayName("Definitional equality test")
    class DefEqTest {
        @Test
        @DisplayName("Definitional equality unfolds definitions and beta-redexes")
        void unfoldsAndReduces() throws TypeError {
            Context cx = context();

            assertDefEq(cx, app(ID, UNIV, UNIV), UNIV, Checker.DefEq.YES);
            assertDefEq(cx, konst("id"), ID, Checker.DefEq.YES);
            assertDefEq(cx, UNIV, konst("A"), Checker.DefEq.NO);
        }

        @Test
        @DisplayName("Definitional equality unfolds chained definitions and let-bound locals")
        void unfoldsChainedDefinitionsAndLocals() throws TypeError {
            Id a = id("a");
            Id b = id("b");
            Id fLet = id("fLet");
            Term ty1 = pi("x", UNIV, UNIV);
            Context cx = context()
                .register("alias1", UNIV, konst("alias2"))
                .register("alias2", UNIV, app(ID, UNIV, UNIV))
                .register(a, UNIV, local(b))
                .register(b, UNIV, konst("alias1"))
                .register(fLet, ty1, lam("x", UNIV, app(ID, UNIV, bound(0))));

            assertDefEq(cx, local(a), UNIV, Checker.DefEq.YES);
            assertDefEq(cx, konst("alias1"), local(b), Checker.DefEq.YES);
            assertDefEq(cx, konst("alias1"), konst("A"), Checker.DefEq.NO);
            assertDefEq(cx, local(fLet), lam("y", UNIV, bound(0)), Checker.DefEq.YES);
        }

        @Test
        @DisplayName("Definitional equality supports alpha-equivalence and eta-expansion")
        void alphaAndEta() throws TypeError {
            Id f = id("f");
            Id g = id("g");
            Term ty1 = pi("x", UNIV, UNIV);
            Term ty2 = pi("x", UNIV, pi("y", UNIV, UNIV));
            Term etaWrapper =
                lam("f", ty2,
                    lam("x", UNIV,
                        lam("y", UNIV, app(bound(2), bound(1), bound(0)))));
            Context cx = context()
                .register(f, ty1)
                .register(g, ty2)
                .register("etaWrapper", pi("f", ty2, ty2), etaWrapper);

            Term renamed = lam("renamed", UNIV, bound(0));
            Term identity = lam("x", UNIV, bound(0));
            assertDefEq(cx, renamed, identity, Checker.DefEq.YES);

            // Single-argument, multi-argument, and partial-application eta.
            assertDefEq(cx, lam("x", UNIV, app(local(f), bound(0))), local(f), Checker.DefEq.YES);
            assertDefEq(cx,
                        lam("x", UNIV, lam("y", UNIV, app(local(g), bound(1), bound(0)))),
                        local(g),
                        Checker.DefEq.YES);
            assertDefEq(cx,
                        lam("y", UNIV, app(local(g), konst("A"), bound(0))),
                        app(local(g), konst("A")),
                        Checker.DefEq.YES);

            // Beta-reduction and definition unfolding interleaved with eta.
            assertDefEq(cx,
                        lam("x", UNIV, app(ID, UNIV, app(local(f), bound(0)))),
                        local(f),
                        Checker.DefEq.YES);
            assertDefEq(cx,
                        lam("x", UNIV, app(local(f), app(K, UNIV, UNIV, bound(0), konst("A")))),
                        local(f),
                        Checker.DefEq.YES);
            assertDefEq(cx, app(konst("etaWrapper"), local(g)), local(g), Checker.DefEq.YES);
        }

        @Test
        @DisplayName("Definitional equality rejects non-eta shapes and free occurrences")
        void rejectsNonEtaShapes() throws TypeError {
            Id f = id("f");
            Id g = id("g");
            Id h = id("h");
            Term ty1 = pi("x", UNIV, UNIV);
            Term ty2 = pi("x", UNIV, pi("y", UNIV, UNIV));
            Context cx = context()
                .register(f, ty1)
                .register(g, ty2)
                .register(h, pi("p", ty1, ty1));

            assertDefEq(cx,
                        lam("x", UNIV, app(local(f), app(local(f), bound(0)))),
                        local(f),
                        Checker.DefEq.NO);
            assertDefEq(cx,
                        lam("x", UNIV, lam("y", UNIV, app(local(g), bound(1), bound(1)))),
                        local(g),
                        Checker.DefEq.NO);
            assertDefEq(cx,
                        lam("x", UNIV, lam("y", UNIV, app(local(g), bound(0), bound(1)))),
                        local(g),
                        Checker.DefEq.NO);
            assertDefEq(cx,
                        lam("x", UNIV, app(local(f), app(K, UNIV, UNIV, konst("A"), bound(0)))),
                        local(f),
                        Checker.DefEq.NO);
            // Variable occurs free under an inner lambda binder.
            assertDefEq(cx,
                        lam("x", UNIV, app(local(h), lam("y", UNIV, bound(1)), bound(0))),
                        app(local(h), local(f)),
                        Checker.DefEq.NO);
            // Variable occurs free inside a Pi domain; inner bound variable does not block eta.
            assertDefEq(cx,
                        lam("x", UNIV, app(local(g), pi("y", bound(0), UNIV), bound(0))),
                        app(local(g), UNIV),
                        Checker.DefEq.NO);
            assertDefEq(cx,
                        lam("x", UNIV, app(local(g), pi("y", UNIV, bound(0)), bound(0))),
                        app(local(g), pi("z", UNIV, bound(0))),
                        Checker.DefEq.YES);
        }

        @Test
        @DisplayName("Definitional equality compares nested binders, applications, and shadowing")
        void comparesNestedStructuresAndShadowing() throws TypeError {
            Id x1 = id("x");
            Id x2 = id("x");
            Id f = id("f");
            Id f2 = id("f2");
            Id g = id("g");
            Id h = id("h");
            Id a = id("a");
            Term ty1 = pi("x", UNIV, UNIV);
            Term ty2 = pi("x", UNIV, pi("y", UNIV, UNIV));
            Context cx = context()
                .register("B", UNIV)
                .register(x1, UNIV)
                .register(x2, UNIV)
                .register(a, konst("A"))
                .register(f, ty1)
                .register(f2, ty1)
                .register(g, ty2)
                .register(h, pi("p", ty1, UNIV));

            // Same name but distinct Term.Id values must differ.
            assertDefEq(cx, local(x1), local(x2), Checker.DefEq.NO);

            // Shadowing must not capture outer local variable.
            Term shadowed = lam("x", UNIV, lam("x", UNIV, app(local(g), local(x1), bound(0))));
            Term renamed = lam("u", UNIV, lam("v", UNIV, app(local(g), local(x1), bound(0))));
            Term usesOuterBinder =
                lam("u", UNIV, lam("v", UNIV, app(local(g), bound(1), bound(0))));
            assertDefEq(cx, shadowed, renamed, Checker.DefEq.YES);
            assertDefEq(cx, shadowed, usesOuterBinder, Checker.DefEq.NO);

            // Reduction inside Lam domain/body.
            assertDefEq(cx,
                        lam("x", app(ID, UNIV, konst("A")), bound(0)),
                        lam("y", konst("A"), bound(0)),
                        Checker.DefEq.YES);
            assertDefEq(cx,
                        lam("x", konst("A"), app(ID, konst("A"), bound(0))),
                        lam("y", konst("A"), bound(0)),
                        Checker.DefEq.YES);
            assertDefEq(cx,
                        lam("x", konst("A"), bound(0)),
                        lam("x", konst("A"), local(a)),
                        Checker.DefEq.NO);

            // Reduction and mismatch inside Pi domain/body.
            assertDefEq(cx,
                        pi("x", app(ID, UNIV, konst("A")), app(ID, UNIV, konst("B"))),
                        pi("y", konst("A"), konst("B")),
                        Checker.DefEq.YES);
            assertDefEq(cx,
                        pi("x", konst("A"), konst("B")),
                        pi("x", konst("B"), konst("B")),
                        Checker.DefEq.NO);
            assertDefEq(cx,
                        pi("x", konst("A"), konst("A")),
                        pi("x", konst("A"), konst("B")),
                        Checker.DefEq.NO);
            assertDefEq(cx,
                        pi("p", ty1, app(local(h), lam("x", UNIV, app(bound(1), bound(0))))),
                        pi("q", ty1, app(local(h), bound(0))),
                        Checker.DefEq.YES);

            // Application arguments, spine lengths, and heads.
            assertDefEq(cx,
                        app(local(h), lam("x", UNIV, app(local(f), bound(0)))),
                        app(local(h), local(f)),
                        Checker.DefEq.YES);
            assertDefEq(cx,
                        app(local(h), lam("x", UNIV, app(local(f), bound(0)))),
                        app(local(h), local(f2)),
                        Checker.DefEq.NO);
            assertDefEq(cx,
                        app(local(f), konst("A")),
                        app(local(g), konst("A"), konst("B")),
                        Checker.DefEq.NO);
            assertDefEq(cx,
                        app(local(f), konst("A")),
                        app(local(f2), konst("A")),
                        Checker.DefEq.NO);
            assertDefEq(cx,
                        app(local(g), konst("A"), konst("A")),
                        app(local(g), konst("A"), konst("B")),
                        Checker.DefEq.NO);
        }

        @Test
        @DisplayName("Definitional equality rejects dangling bound and unregistered variables")
        void rejectsInvalidTerms() {
            Context cx = context();

            assertThrows(IllegalArgumentException.class, () -> Checker.defEq(cx, bound(0), UNIV));
            assertThrows(IllegalArgumentException.class, () -> Checker.defEq(cx, UNIV, bound(0)));
            assertThrows(IllegalArgumentException.class,
                         () -> Checker.defEq(cx, konst("missing"), UNIV));
            assertThrows(IllegalArgumentException.class,
                         () -> Checker.defEq(cx, local("missing"), UNIV));
        }

        private static void assertDefEq(Context cx, Term lhs, Term rhs, Checker.DefEq expected)
            throws TypeError
        {
            Term lhsType = Checker.infer(cx, lhs);
            Checker.check(cx, rhs, lhsType);

            assertEquals(expected, Checker.defEq(cx, lhs, rhs));
            assertEquals(expected, Checker.defEq(cx, rhs, lhs));
            assertEquals(expected == Checker.DefEq.YES,
                         NormalForm.nfEta(cx, lhs).equals(NormalForm.nfEta(cx, rhs)));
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
        @DisplayName("Inference rejects ill-formed Pi types")
        void rejectsIllFormedPiTypes() {
            Context cx = contextWithBuiltins();

            assertThrows(TypeError.class,
                         () -> Checker.infer(cx, pi("x", Builtins.NAT, Builtins.ZERO)));
            assertThrows(TypeError.class, () -> Checker.infer(cx, pi("x", K, UNIV)));
            assertThrows(TypeError.class, () -> Checker.infer(cx, pi("x", UNIV, K)));
        }

        @Test
        @DisplayName("Check adds diagnostic trace when expected type is ill-formed")
        void checkAddsTraceForIllFormedExpectedType() {
            Context cx = context();

            TypeError err = assertThrows(TypeError.class, () -> Checker.check(cx, ID, K));
            assertFalse(err.traces().isEmpty());
            assertTrue(err.traces().getFirst().message().contains("not a well-formed type"));
        }

        @Test
        @DisplayName("Inference rejects dangling bound and unregistered variables")
        void rejectsInvalidTerms() {
            Context cx = context();

            assertThrows(IllegalArgumentException.class,
                         () -> Checker.infer(cx, konst("missing")));
            assertThrows(IllegalArgumentException.class,
                         () -> Checker.infer(cx, local("missing")));
            assertThrows(IllegalArgumentException.class, () -> Checker.infer(cx, bound(0)));
        }

        @Test
        @DisplayName("Declaration and definition validate globals without polluting on failure")
        void declaresAndDefinesGlobals() throws TypeError {
            Context cx = Context.make();

            assertThrows(TypeError.class, () -> Checker.declare(cx, "A", ID));
            Checker.declare(cx, "A", UNIV);
            assertEquals(UNIV, Checker.infer(cx, konst("A")));

            assertThrows(TypeError.class, () -> Checker.define(cx, "id", ID, ID));
            assertThrows(TypeError.class, () -> Checker.define(cx, "id", UNIV, ID));
            Checker.define(cx, "id", ID_TYPE, ID);
            assertEquals(ID_TYPE, Checker.infer(cx, konst("id")));
            assertEquals(Checker.DefEq.YES, Checker.defEq(cx, konst("id"), ID));

            assertThrows(IllegalArgumentException.class, () -> Checker.declare(cx, "A", UNIV));
        }

        @Test
        @DisplayName("Check handles eta-equivalence and dependent Pi instantiation")
        void checksEtaViaDependentPi() throws TypeError {
            Context cx = contextWithBuiltins();
            Checker.declare(cx, "A", UNIV);
            Term aToA = pi("x", konst("A"), konst("A"));
            Checker.declare(cx, "f", aToA);

            Term proof = app(Builtins.REFL, aToA, konst("f"));
            Term etaType = app(Builtins.EQ, aToA, konst("f"),
                               lam("x", konst("A"), app(konst("f"), bound(0))));
            Checker.check(cx, proof, etaType);

            Term reflFun = lam("x", konst("A"), app(Builtins.REFL, konst("A"), bound(0)));
            Term reflFunType = pi("x", konst("A"),
                                  app(Builtins.EQ, konst("A"), bound(0), bound(0)));
            Checker.check(cx, reflFun, reflFunType);
        }

        @Test
        @DisplayName("Definition checks equality symmetry derived from J")
        void definesSymmetryWithJ() throws TypeError {
            Context cx = contextWithBuiltins();
            Checker.declare(cx, "A", UNIV);
            Checker.declare(cx, "a", konst("A"));

            Term symType =
                pi("A", UNIV,
                   pi("x", bound(0),
                      pi("y", bound(1),
                         pi("p", app(Builtins.EQ, bound(2), bound(1), bound(0)),
                            app(Builtins.EQ, bound(3), bound(1), bound(2))))));
            Term motive =
                lam("y", bound(3),
                    lam("q", app(Builtins.EQ, bound(4), bound(3), bound(0)),
                        app(Builtins.EQ, bound(5), bound(1), bound(4))));
            Term base = app(Builtins.REFL, bound(3), bound(2));
            Term sym =
                lam("A", UNIV,
                    lam("x", bound(0),
                        lam("y", bound(1),
                            lam("p", app(Builtins.EQ, bound(2), bound(1), bound(0)),
                                app(konst("J"), bound(3), bound(2), motive, base,
                                    bound(1), bound(0))))));

            Checker.define(cx, "sym", symType, sym);
            Term applied = app(konst("sym"), konst("A"), konst("a"), konst("a"),
                               app(Builtins.REFL, konst("A"), konst("a")));
            assertEquals(app(Builtins.EQ, konst("A"), konst("a"), konst("a")),
                         Checker.infer(cx, applied));
        }

        @Test
        @DisplayName("Inference preserves outer type under shadowing binders")
        void handlesShadowingInNestedLambdas() throws TypeError {
            Context cx = context();
            Term term = lam("A", UNIV, lam("x", bound(0), lam("A", UNIV, bound(1))));
            Term expectedType = pi("A", UNIV, pi("x", bound(0), pi("A", UNIV, bound(2))));

            assertEquals(expectedType, Checker.infer(cx, term));
            Checker.check(cx, term, expectedType);
        }

        @Test
        @DisplayName("Inference checks built-in constructors, eliminators, and Vec lengths")
        void infersBuiltins() throws TypeError {
            Context cx = contextWithBuiltins();
            Term motive = lam("n", Builtins.NAT, UNIV);
            Term step = lam("n", Builtins.NAT, lam("ih", UNIV, UNIV));
            Term application = app(Builtins.NAT_ELIM, motive, UNIV, step, Builtins.ZERO);

            assertEquals(UNIV, Checker.infer(cx, Builtins.NAT));
            assertEquals(Builtins.NAT, Checker.infer(cx, Builtins.ZERO));
            assertEquals(Builtins.NAT, Checker.infer(cx, app(Builtins.SUC, Builtins.ZERO)));
            assertEquals(UNIV, Checker.infer(cx, application));

            Term v0 = app(Builtins.VNIL, Builtins.NAT);
            Term v1 = app(Builtins.VCONS, Builtins.NAT, Builtins.ZERO, Builtins.ZERO, v0);
            Checker.check(cx, v1, app(Builtins.VEC, Builtins.NAT, nat(1)));
            assertEquals(Builtins.NAT, Checker.infer(cx, vlen(Builtins.NAT, nat(1), v1)));
            assertThrows(TypeError.class,
                         () -> Checker.infer(cx,
                                             app(Builtins.VCONS, Builtins.NAT,
                                                 Builtins.ZERO, Builtins.ZERO, v1)));
        }
    }
}
