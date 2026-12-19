package adze.ch01.core;

import adze.util.SourceLoc;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static adze.ch01.core.ContextProvider.*;
import static adze.ch01.core.Term.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;


@DisplayName("Reducer test")
public class ReduceTest {
    @Nested
    @DisplayName("Substitution, open, close, and instantiate test")
    class SubstTest {
        @Test
        @DisplayName("open and close + recreate invert across nested Lam and Pi binders")
        void openCloseNestedLamAndPi() {
            Term body = pi("y", bound(0), lam("z", bound(1), app(bound(2), bound(1), bound(0))));
            Term.Pi binder = pi("x", UNIV, body);
            Id x = id("x");

            Term opened = Reduce.open(binder, x);
            Term expectedOpened =
                pi("y", local(x), lam("z", local(x), app(local(x), bound(1), bound(0))));
            assertEquals(expectedOpened, opened);

            Term.Pi recreated = binder.recreate(binder.varName(), binder.type(),
                                                Reduce.close(opened, x), binder.loc());
            assertEquals(binder, recreated);
        }

        @Test
        @DisplayName("open leaves deeper dangling bound indices untouched")
        void openIgnoresDeeperBoundIndices() {
            Term.Lam binder = lam("x", UNIV, app(bound(0), bound(1), bound(2)));
            Id x = id("x");

            assertEquals(app(local(x), bound(1), bound(2)), Reduce.open(binder, x));
        }

        @Test
        @DisplayName("close distinguishes local Ids by object identity and ignores constants")
        void closeUsesObjectIdentity() {
            Id target = id("x");
            Id sameName = id("x");
            Term body = lam("y", local(sameName),
                            app(local(target), local(sameName), konst("x")));

            Term expected = lam("y", local(sameName),
                                app(bound(1), local(sameName), konst("x")));
            assertEquals(expected, Reduce.close(body, target));
        }

        @Test
        @DisplayName("inst substitutes only the outermost binder and works on Lam and Pi binders")
        void instOutermostBinder() {
            Term.Lam lamBinder = lam("x", UNIV, lam("y", bound(0), bound(1)));
            assertEquals(lam("y", UNIV, UNIV), Reduce.inst(lamBinder, UNIV));

            Term.Pi piBinder = pi("x", UNIV, pi("y", bound(0), app(bound(1), bound(0))));
            assertEquals(pi("y", NAT_CONST, app(NAT_CONST, bound(0))),
                         Reduce.inst(piBinder, NAT_CONST));

            Term.Lam unused = lam("x", UNIV, lam("y", UNIV, bound(0)));
            assertEquals(lam("y", UNIV, bound(0)), Reduce.inst(unused, NAT_CONST));
        }

        @Test
        @DisplayName("inst flattens applications when substituting an application in head position")
        void instFlattensApplicationHead() {
            Term.Lam binder = lam("f", UNIV, app(bound(0), konst("a")));
            Term image = app(konst("g"), konst("b"));

            assertEquals(app(konst("g"), konst("b"), konst("a")), Reduce.inst(binder, image));
        }

        @Test
        @DisplayName("subst tracks depth across App, binder domains, and binder bodies")
        void substTracksDepthAndFlattens() {
            List<Integer> depths = new ArrayList<>();
            Term term = lam("x", konst("d"),
                            app(konst("d"),
                                pi("y", konst("d"), konst("d"))));

            Term result = Reduce.subst(term,
                                       (var, depth) -> {
                                           if (var instanceof Const(String name, _)
                                               && name.equals("d"))
                                           {
                                               depths.add(depth);
                                               return true;
                                           }
                                           return false;
                                       },
                                       (var, depth) -> bound(depth));

            assertEquals(List.of(0, 1, 1, 2), depths);
            assertEquals(lam("x", bound(0), app(bound(1), pi("y", bound(1), bound(2)))), result);

            Term appFlattened = Reduce.subst(app(konst("f"), konst("x")),
                                             (var, _) -> var.equals(konst("f")),
                                             (_, _) -> app(konst("g"), konst("h")));
            assertEquals(app(konst("g"), konst("h"), konst("x")), appFlattened);
            assertEquals(UNIV, Reduce.subst(UNIV, (_, _) -> true, (_, _) -> konst("bad")));
        }
    }

    @Nested
    @DisplayName("Weak head normal form test")
    class WhnfTest {
        @Test
        @DisplayName("WHNF stops at universes, lambdas, and Pi types without reducing interiors")
        void stopsAtValues() {
            Context cx = context();
            Term redex = app(ID, UNIV, UNIV);
            Term lambda = lam("x", redex, redex);
            Term piType = pi("x", redex, redex);

            assertEquals(UNIV, Reduce.whnf(cx, UNIV));
            assertEquals(lambda, Reduce.whnf(cx, lambda));
            assertEquals(piType, Reduce.whnf(cx, piType));
        }

        @Test
        @DisplayName("WHNF unfolds chained constant definitions and let-bound locals")
        void unfoldsChainedDefinitionsAndLocals() {
            Id a = id("a");
            Id b = id("b");
            Context cx = context()
                .register("alias1", UNIV, konst("alias2"))
                .register("alias2", UNIV, app(ID, UNIV, UNIV))
                .register(a, UNIV, local(b))
                .register(b, UNIV, konst("alias1"));

            assertEquals(UNIV, Reduce.whnf(cx, konst("alias1")));
            assertEquals(UNIV, Reduce.whnf(cx, local(a)));
        }

        @Test
        @DisplayName("WHNF preserves neutral variables and builtin constants")
        void preservesNeutralAndBuiltins() {
            Id x = id("x");
            Context cx = contextWithBuiltins()
                .register("A", UNIV)
                .register(x, Builtins.NAT);

            assertEquals(local(x), Reduce.whnf(cx, local(x)));
            assertEquals(konst("A"), Reduce.whnf(cx, konst("A")));
            assertEquals(Builtins.NAT_ELIM, Reduce.whnf(cx, Builtins.NAT_ELIM));
        }

        @Test
        @DisplayName("WHNF reduces multi-argument, partial, and over-applied beta-redexes")
        void reducesBetaApplications() {
            Id f = id("f");
            Context cx = context().register(f, pi("x", UNIV, UNIV));

            // (λx. λy. x) A B -> A
            assertEquals(konst("A"), Reduce.whnf(cx, app(K, UNIV, UNIV, konst("A"), konst("B"))));

            // Partial application stops at lambda
            Term partial = app(ID, UNIV);
            assertEquals(lam("x", UNIV, bound(0)), Reduce.whnf(cx, partial));

            // Head redex yields lambda which consumes remaining argument
            Term headRedex = app(app(lam("g", UNIV, bound(0)), ID), UNIV, konst("A"));
            assertEquals(konst("A"), Reduce.whnf(cx, headRedex));

            // Result of beta-reduction is a neutral variable applied to remaining argument
            Term overApplied = app(lam("g", UNIV, bound(0)), local(f), app(ID, UNIV, UNIV));
            assertEquals(app(local(f), app(ID, UNIV, UNIV)), Reduce.whnf(cx, overApplied));

            // Flattening when beta body is already an App
            Term appBody = app(lam("x", UNIV, app(local(f), bound(0))),
                               UNIV,
                               konst("A"));
            assertEquals(app(local(f), UNIV, konst("A")), Reduce.whnf(cx, appBody));
        }

        @Test
        @DisplayName("WHNF reduces nat_elim on zero and successor and unfolds scrutinee")
        void reducesNatElim() {
            Id n = id("n");
            Context cx = contextWithBuiltins()
                .register(n, Builtins.NAT)
                .register("two", Builtins.NAT, nat(2));
            Term motive = lam("_", Builtins.NAT, Builtins.NAT);
            Term step = lam("_", Builtins.NAT,
                            lam("ih", Builtins.NAT, app(Builtins.SUC, bound(0))));

            assertEquals(nat(3), Reduce.whnf(cx, add(Builtins.ZERO, nat(3))));

            Term rec = app(Builtins.NAT_ELIM, motive, nat(3), step, nat(1));
            assertEquals(app(Builtins.SUC, rec), Reduce.whnf(cx, add(konst("two"), nat(3))));

            Term neutralApp = add(local(n), nat(3));
            assertEquals(neutralApp, Reduce.whnf(cx, neutralApp));

            Term partial = app(Builtins.NAT_ELIM, motive, nat(3));
            assertEquals(partial, Reduce.whnf(cx, partial));
        }

        @Test
        @DisplayName("WHNF leaves neutral arguments unreduced while NF reduces them")
        void whnfAndNfHaveDifferentStrength() {
            Id f = id("f");
            Context cx = context().register(f, pi("x", UNIV, UNIV));
            Term redex = app(lam("x", UNIV, bound(0)), UNIV);
            Term term = app(local(f), redex);

            assertEquals(term, Reduce.whnf(cx, term));
            assertEquals(app(local(f), UNIV), NormalForm.nf(cx, term));

            Term appliedDef = app(konst("id"), UNIV, UNIV);
            assertEquals(UNIV, Reduce.whnf(cx, appliedDef));
            assertEquals(UNIV, NormalForm.nf(cx, appliedDef));
            assertEquals(ID, NormalForm.nf(cx, konst("id")));
        }

        @Test
        @DisplayName("WHNF reduces vec_elim on vnil and vcons and stalls on neutral or mismatch")
        void reducesVecElim() {
            Id xs = id("xs");
            Term vecNatOne = app(Builtins.VEC, Builtins.NAT, nat(1));
            Context cx = contextWithBuiltins().register(xs, vecNatOne);

            Term v0 = app(Builtins.VNIL, Builtins.NAT);
            Term v1 = app(Builtins.VCONS, Builtins.NAT, Builtins.ZERO, Builtins.ZERO, v0);
            Term v2 = app(Builtins.VCONS, Builtins.NAT, nat(1), nat(1), v1);

            assertEquals(Builtins.ZERO, Reduce.whnf(cx, vlen(Builtins.NAT, Builtins.ZERO, v0)));

            Term motive = vecLenMotive(Builtins.NAT);
            Term step = vecLenStep(Builtins.NAT);
            Term expectedTailRec = app(Builtins.VEC_ELIM, Builtins.NAT, motive,
                                       Builtins.ZERO, step, nat(1), v1);
            assertEquals(app(Builtins.SUC, expectedTailRec),
                         Reduce.whnf(cx, vlen(Builtins.NAT, nat(2), v2)));

            Term neutral = vlen(Builtins.NAT, nat(1), local(xs));
            assertEquals(neutral, Reduce.whnf(cx, neutral));

            Term mismatched = vlen(Builtins.NAT, nat(1), v0);
            assertEquals(mismatched, Reduce.whnf(cx, mismatched));

            Term partial = app(Builtins.VEC_ELIM, Builtins.NAT, motive);
            assertEquals(partial, Reduce.whnf(cx, partial));
        }

        @Test
        @DisplayName("WHNF reduces J on reducible refl proofs and stalls on neutral proofs")
        void reducesJ() {
            Id q = id("q");
            Context cx = contextWithBuiltins()
                .register("myRefl",
                          app(Builtins.EQ, Builtins.NAT, Builtins.ZERO, Builtins.ZERO),
                          app(Builtins.REFL, Builtins.NAT, Builtins.ZERO))
                .register(q, app(Builtins.EQ, Builtins.NAT, Builtins.ZERO, Builtins.ZERO));

            Term motive = lam("y", Builtins.NAT,
                              lam("p", app(Builtins.EQ, Builtins.NAT, Builtins.ZERO, bound(0)),
                                  UNIV));
            Term base = app(ID, UNIV, Builtins.NAT);
            Term jApp = app(konst("J"), Builtins.NAT, Builtins.ZERO, motive, base,
                            Builtins.ZERO, konst("myRefl"));
            assertEquals(Builtins.NAT, Reduce.whnf(cx, jApp));

            Term neutralJ = app(konst("J"), Builtins.NAT, Builtins.ZERO, motive, base,
                                Builtins.ZERO, local(q));
            assertEquals(neutralJ, Reduce.whnf(cx, neutralJ));

            Term partialJ = app(konst("J"), Builtins.NAT, Builtins.ZERO);
            assertEquals(partialJ, Reduce.whnf(cx, partialJ));
        }

        @Test
        @DisplayName("WHNF rejects dangling bound variables and unregistered variables")
        void rejectsInvalidTerms() {
            Context cx = context();

            assertThrows(IllegalArgumentException.class, () -> Reduce.whnf(cx, bound(0)));
            assertThrows(IllegalArgumentException.class, () -> Reduce.whnf(cx, konst("missing")));
            assertThrows(IllegalArgumentException.class, () -> Reduce.whnf(cx, local("missing")));
        }
    }

    @Nested
    @DisplayName("Beta normal form test")
    class NfTest {
        @Test
        @DisplayName("NF reduces inside Lam and Pi domains and bodies")
        void reducesInsideBinders() {
            Context cx = context();
            Term redexType = app(ID, UNIV, UNIV);
            Term lambda = lam("x", redexType, app(ID, UNIV, bound(0)));
            Term piType = pi("x", redexType, app(ID, UNIV, bound(0)));

            assertEquals(lam("x", UNIV, bound(0)), NormalForm.nf(cx, lambda));
            assertEquals(pi("x", UNIV, bound(0)), NormalForm.nf(cx, piType));
        }

        @Test
        @DisplayName("NF handles shadowing without variable capture or leaking locals")
        void handlesShadowingWithoutCapture() {
            Id outerX = id("x");
            Context cx = context().register(outerX, UNIV);
            Term term = lam("x", UNIV,
                            lam("x", UNIV,
                                app(local(outerX), bound(1), bound(0))));

            assertEquals(term, NormalForm.nf(cx, term));
        }

        @Test
        @DisplayName("NF unfolds chained definitions and let-bound locals recursively")
        void unfoldsChainedDefinitionsAndLocals() {
            Id x = id("x");
            Id y = id("y");
            Context cx = context()
                .register("c1", UNIV, konst("c2"))
                .register("c2", UNIV, lam("z", UNIV, app(ID, UNIV, bound(0))))
                .register(x, UNIV, local(y))
                .register(y, UNIV, konst("c1"));

            Term expected = lam("z", UNIV, bound(0));
            assertEquals(expected, NormalForm.nf(cx, konst("c1")));
            assertEquals(expected, NormalForm.nf(cx, local(x)));
        }

        @Test
        @DisplayName("NF normalizes arguments of neutral applications and stuck builtins")
        void normalizesStuckBuiltinArguments() {
            Id n = id("n");
            Context cx = contextWithBuiltins().register(n, Builtins.NAT);
            Term motive = lam("_", Builtins.NAT, app(ID, UNIV, Builtins.NAT));
            Term base = app(ID, Builtins.NAT, Builtins.ZERO);
            Term step = lam("_", Builtins.NAT,
                            lam("ih", Builtins.NAT, app(ID, Builtins.NAT, bound(0))));
            Term stuck = app(Builtins.NAT_ELIM, motive, base, step, local(n));

            Term expected = app(Builtins.NAT_ELIM,
                                lam("_", Builtins.NAT, Builtins.NAT),
                                Builtins.ZERO,
                                lam("_", Builtins.NAT, lam("ih", Builtins.NAT, bound(0))),
                                local(n));
            assertEquals(expected, NormalForm.nf(cx, stuck));

            Term underApplied = app(Builtins.NAT_ELIM, motive, base);
            Term expectedUnderApplied = app(Builtins.NAT_ELIM,
                                            lam("_", Builtins.NAT, Builtins.NAT),
                                            Builtins.ZERO);
            assertEquals(expectedUnderApplied, NormalForm.nf(cx, underApplied));
        }

        @Test
        @DisplayName("NF computes full recursive nat_elim and vec_elim results")
        void computesRecursiveBuiltins() {
            Context cx = contextWithBuiltins();

            assertEquals(nat(5), NormalForm.nf(cx, add(nat(2), nat(3))));

            Term v0 = app(Builtins.VNIL, Builtins.NAT);
            Term v1 = app(Builtins.VCONS, Builtins.NAT, Builtins.ZERO, Builtins.ZERO, v0);
            Term v2 = app(Builtins.VCONS, Builtins.NAT, nat(1), nat(1), v1);
            assertEquals(nat(2), NormalForm.nf(cx, vlen(Builtins.NAT, nat(2), v2)));
        }

        @Test
        @DisplayName("NF applies extra arguments after a builtin reduces to a lambda")
        void reducesOverAppliedBuiltin() {
            Context cx = contextWithBuiltins();
            Term motive = lam("_", Builtins.NAT, pi("x", Builtins.NAT, Builtins.NAT));
            Term base = lam("x", Builtins.NAT, bound(0));
            Term step = lam("_", Builtins.NAT,
                            lam("ih", pi("x", Builtins.NAT, Builtins.NAT),
                                lam("x", Builtins.NAT,
                                    app(Builtins.SUC, app(bound(1), bound(0))))));

            Term overApplied = app(Builtins.NAT_ELIM, motive, base, step, nat(1), nat(2));
            assertEquals(nat(3), NormalForm.nf(cx, overApplied));
        }

        @Test
        @DisplayName("NF reduces J when the proof normalizes to refl")
        void reducesJAfterNormalizingProof() {
            Context cx = contextWithBuiltins();
            Term proof = app(lam("x", Builtins.NAT, app(Builtins.REFL, Builtins.NAT, bound(0))),
                             Builtins.ZERO);
            Term motive = lam("y", Builtins.NAT,
                              lam("p", app(Builtins.EQ, Builtins.NAT, Builtins.ZERO, bound(0)),
                                  Builtins.NAT));
            Term base = app(lam("x", Builtins.NAT, bound(0)), nat(2));
            Term jApp = app(konst("J"), Builtins.NAT, Builtins.ZERO, motive, base,
                            Builtins.ZERO, proof);

            assertEquals(nat(2), NormalForm.nf(cx, jApp));
        }

        @Test
        @DisplayName("NF rejects dangling bound variables and unregistered variables")
        void rejectsInvalidTerms() {
            Context cx = context();

            assertThrows(IllegalArgumentException.class, () -> NormalForm.nf(cx, bound(0)));
            assertThrows(IllegalArgumentException.class, () -> NormalForm.nf(cx, konst("missing")));
            assertThrows(IllegalArgumentException.class, () -> NormalForm.nf(cx, local("missing")));
        }
    }

    @Nested
    @DisplayName("Eta contraction and beta-eta normal form test")
    class EtaTest {
        @Test
        @DisplayName("etaContract reduces single, multi-argument, and nested eta-redexes")
        void contractsNestedEtaRedexes() {
            Term f = konst("f");
            Term g = konst("g");
            Term a = konst("a");

            assertEquals(f, NormalForm.etaContract(lam("x", UNIV, app(f, bound(0)))));
            assertEquals(app(f, a),
                         NormalForm.etaContract(lam("x", UNIV, app(f, a, bound(0)))));
            assertEquals(f,
                         NormalForm.etaContract(lam("x", UNIV,
                                                    lam("y", UNIV, app(f, bound(1), bound(0))))));
            assertEquals(app(f, g),
                         NormalForm.etaContract(app(f, lam("x", UNIV, app(g, bound(0))))));
        }

        @Test
        @DisplayName("etaContract reduces inside binder domains and Pi bodies but not Pi itself")
        void contractsInsideBindersButNotPi() {
            Term f = konst("f");
            Term etaF = lam("y", UNIV, app(f, bound(0)));

            assertEquals(lam("x", f, bound(0)),
                         NormalForm.etaContract(lam("x", etaF, bound(0))));
            assertEquals(pi("x", f, f),
                         NormalForm.etaContract(pi("x", etaF, etaF)));

            Term piEtaLike = pi("x", UNIV, app(f, bound(0)));
            assertEquals(piEtaLike, NormalForm.etaContract(piEtaLike));
        }

        @Test
        @DisplayName("etaContract rejects free occurrences and non-eta shapes")
        void respectsFreeOccurrenceAndShape() {
            Term f = konst("f");
            Term g = konst("g");
            Term a = konst("a");

            Term selfApp = lam("x", UNIV, app(bound(0), bound(0)));
            Term repeatedArg = lam("x", UNIV, app(f, bound(0), bound(0)));
            Term nestedArg = lam("x", UNIV, app(f, app(g, bound(0)), bound(0)));
            Term underLam = lam("x", UNIV, app(f, lam("y", UNIV, bound(1)), bound(0)));
            Term inPiDomain = lam("x", UNIV, app(f, pi("y", bound(0), UNIV), bound(0)));
            Term wrongLast = lam("x", UNIV, app(f, bound(0), a));
            Term identity = lam("x", UNIV, bound(0));

            assertEquals(selfApp, NormalForm.etaContract(selfApp));
            assertEquals(repeatedArg, NormalForm.etaContract(repeatedArg));
            assertEquals(nestedArg, NormalForm.etaContract(nestedArg));
            assertEquals(underLam, NormalForm.etaContract(underLam));
            assertEquals(inPiDomain, NormalForm.etaContract(inPiDomain));
            assertEquals(wrongLast, NormalForm.etaContract(wrongLast));
            assertEquals(identity, NormalForm.etaContract(identity));
        }

        @Test
        @DisplayName("nfEta normalizes beta-redexes and definitions before eta-contracting")
        void nfEtaCombinesBetaAndEta() {
            Id f = id("f");
            Context cx = context()
                .register(f, pi("x", UNIV, pi("y", UNIV, UNIV)))
                .register("etaWrapper",
                          UNIV,
                          lam("g", UNIV,
                              lam("x", UNIV,
                                  lam("y", UNIV, app(bound(2), bound(1), bound(0))))));

            assertEquals(local(f), NormalForm.nfEta(cx, app(konst("etaWrapper"), local(f))));
        }
    }

    private static final Term NAT_CONST = konst("Nat", SourceLoc.NIL);
}
