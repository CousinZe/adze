package club.doki7.adze.ch01.core;

import kala.collection.immutable.ImmutableSeq;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;


class CheckerTest {
    @Test
    void equalsIsAlphaEquivalence() {
        assertEquals(Term.lam("x", NAT, b(0)), Term.lam("y", NAT, b(0)));
        assertEquals(Term.lam("x", NAT, b(0)).hashCode(), Term.lam("y", NAT, b(0)).hashCode());
        assertNotEquals(Term.lam("x", NAT, b(0)), Term.pi("x", NAT, b(0)));
        assertNotEquals(Term.lam("x", NAT, b(0)), Term.lam("x", NAT, ZERO));
        assertNotEquals(Term.var(Name.free("x")), Term.var(Name.free("x")));
    }

    @Test
    void whnfReducesAfterSubstitution() {
        Context cx = context();
        // (λx:Nat. (λy:Nat. y) x) zero  ~>  zero
        Term term = Term.app(Term.lam("x", NAT, Term.app(Term.lam("y", NAT, b(0)), b(0))), ZERO);
        assertEquals(ZERO, Checker.whnf(cx, term));
        // Endo Nat  ~>  Nat -> Nat
        assertEquals(arrow(NAT, NAT), Checker.whnf(cx, Term.app(ENDO, NAT)));
    }

    @Test
    void nfNormalisesUnderBinders() {
        Context cx = context();
        // id (∀A:Type. A -> A) id Nat  ~>  λx:Nat. x
        Term term = Term.app(ID, POLY_ID_TYPE, ID, NAT);
        assertEquals(Term.lam("x", NAT, b(0)), Checker.nf(cx, term));
        // λx:Nat. Endo Nat  ~>  λx:Nat. ∀_:Nat. Nat
        assertEquals(Term.lam("x", NAT, arrow(NAT, NAT)),
                     Checker.nf(cx, Term.lam("x", NAT, Term.app(ENDO, NAT))));
    }

    @Test
    void etaContract() {
        // λx:Nat. λy:Nat. f x y  ~>  f
        Term fxy = Term.lam("x", NAT, Term.lam("y", NAT, Term.app(F, b(1), b(0))));
        assertEquals(F, Checker.etaContract(fxy));
        // λx:Nat. f zero x  ~>  f zero
        Term fZeroX = Term.lam("x", NAT, Term.app(F, ZERO, b(0)));
        assertEquals(Term.app(F, ZERO), Checker.etaContract(fZeroX));
        // λx:Nat. f x x is not an η-redex
        Term fxx = Term.lam("x", NAT, Term.app(F, b(0), b(0)));
        assertEquals(fxx, Checker.etaContract(fxx));
        // λx:Nat. λy:Nat. f y x: inner body is not an η-redex, so neither is the outer
        Term fyx = Term.lam("x", NAT, Term.lam("y", NAT, Term.app(F, b(0), b(1))));
        assertEquals(fyx, Checker.etaContract(fyx));
    }

    @Test
    void defEqAgreesWithNormalForm() {
        Context cx = context();
        ImmutableSeq<Case> cases = ImmutableSeq.of(
            // δβ: the motivating example from the paper
            new Case(Term.app(ENDO, NAT), arrow(NAT, NAT), true),
            // η, both directions and nested
            new Case(Term.lam("x", NAT, Term.app(SUCC, b(0))), SUCC, true),
            new Case(F, Term.lam("x", NAT, Term.lam("y", NAT, Term.app(F, b(1), b(0)))), true),
            new Case(Term.lam("x", NAT, Term.app(F, b(0))), F, true),
            // η must not fire when the variable occurs elsewhere
            new Case(Term.lam("x", NAT, Term.app(F, b(0), b(0))), F, false),
            // argument order matters
            new Case(Term.lam("x", NAT, Term.lam("y", NAT, Term.app(F, b(0), b(1)))), F, false),
            // rigid heads with differing spines
            new Case(Term.app(F, ZERO), Term.app(F, Term.app(SUCC, ZERO)), false),
            new Case(Term.app(F, ZERO), SUCC, false),
            // defined head: spine lengths 3 and 1, yet equal
            new Case(Term.app(ID, POLY_ID_TYPE, ID, NAT), Term.app(ID, NAT), true),
            // β inside arguments of a rigid head
            new Case(Term.app(SUCC, Term.app(ID, NAT, ZERO)), Term.app(SUCC, ZERO), true),
            // Π-types: domains and codomains are compared
            new Case(POLY_ID_TYPE, Term.pi("B", UNIV, arrow(b(0), b(1))), true),
            new Case(arrow(NAT, NAT), arrow(NAT, UNIV), false),
            new Case(Term.lam("x", NAT, b(0)), Term.pi("x", NAT, b(0)), false)
        );

        for (Case c : cases) {
            boolean byDefEq = Checker.defEq(cx, c.lhs, c.rhs) == Checker.DefEq.YES;
            boolean byNf = Checker.etaContract(Checker.nf(cx, c.lhs))
                .equals(Checker.etaContract(Checker.nf(cx, c.rhs)));
            assertEquals(c.expected, byDefEq, "defEq: " + c);
            assertEquals(c.expected, byNf, "nf: " + c);
        }
    }

    private record Case(Term lhs, Term rhs, boolean expected) {}

    private static final Term UNIV = Term.UNIV;
    private static final Term NAT = Term.var(Name.konst("Nat"));
    private static final Term ZERO = Term.var(Name.konst("zero"));
    private static final Term SUCC = Term.var(Name.konst("succ"));
    private static final Term F = Term.var(Name.konst("f"));
    private static final Term ENDO = Term.var(Name.konst("Endo"));
    private static final Term ID = Term.var(Name.konst("id"));
    /// {@code ∀A:Type. A -> A}
    private static final Term POLY_ID_TYPE = Term.pi("A", UNIV, Term.pi("_", b(0), b(1)));

    private static Context context() {
        return Context.make()
            .register(Name.konst("Nat"), UNIV)
            .register(Name.konst("zero"), NAT)
            .register(Name.konst("succ"), arrow(NAT, NAT))
            .register(Name.konst("f"), arrow(NAT, arrow(NAT, NAT)))
            .register(Name.konst("Endo"),
                      arrow(UNIV, UNIV),
                      Term.lam("A", UNIV, Term.pi("_", b(0), b(1))))
            .register(Name.konst("id"),
                      POLY_ID_TYPE,
                      Term.lam("A", UNIV, Term.lam("x", b(0), b(0))));
    }

    private static Term b(int dbi) {
        return Term.var(Name.bound(dbi));
    }

    /// Non-dependent function type; {@code codomain} must not refer to the new binder.
    private static Term arrow(Term domain, Term codomain) {
        return Term.pi("_", domain, codomain);
    }
}
