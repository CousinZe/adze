package club.doki7.adze.ch01.core;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static club.doki7.adze.ch01.core.Term.bound;
import static club.doki7.adze.ch01.core.Term.lam;
import static club.doki7.adze.ch01.core.Term.pi;
import static club.doki7.adze.ch01.core.Term.UNIV;


@DisplayName("Type checker test")
public class CheckerTest {
    @Nested
    @DisplayName("Definitional equality test")
    class DefEqTest {
        @Test
        @DisplayName("Basic definitional equality test")
        void test1() {
        }
    }

    @Nested
    @DisplayName("Substitution test")
    class ReduceTest {
        @Test
        @DisplayName("Open-closing should be identity")
        void test1() {
        }
    }

    static Context context() {
        return CONTEXT.fork();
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
