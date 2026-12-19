package club.doki7.adze.ch02.core;

import club.doki7.adze.exc.TypeError;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static club.doki7.adze.ch02.core.Term.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;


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

    @Nested
    @DisplayName("Meta variable test")
    class MetaTest {
        @Test
        @DisplayName("Definitional equality with meta variables")
        void testDefEq() throws TypeError {
            Context cx = context();
            Id m = id("m");
            Id n = id("n");
            Term metaType = pi("A", UNIV, UNIV);
            MetaContext mcx = new MetaContext()
                .put(m, metaType)
                .put(n, metaType);

            assertEquals(Checker.DefEq.YES, Checker.defEq(cx, mcx, meta(m), meta(m)));
            assertEquals(Checker.DefEq.STUCK, Checker.defEq(cx, mcx, meta(m), meta(n)));
            assertEquals(Checker.DefEq.STUCK, Checker.defEq(cx, mcx, meta(m), UNIV));
            assertEquals(Checker.DefEq.STUCK, Checker.defEq(cx, mcx, UNIV, meta(m)));

            MetaContext solved = new MetaContext().put(m, UNIV, UNIV);
            assertEquals(Checker.DefEq.YES, Checker.defEq(cx, solved, meta(m), UNIV));

            Term app1 = app(meta(m), UNIV);
            Term app2 = app(meta(n), UNIV);
            Term app3 = app(meta(m), K_TYPE);
            assertEquals(UNIV, Checker.infer(cx, mcx, app1));
            assertEquals(UNIV, Checker.infer(cx, mcx, app2));
            assertEquals(UNIV, Checker.infer(cx, mcx, app3));
            assertEquals(Checker.DefEq.YES, Checker.defEq(cx, mcx, app1, app1));
            assertEquals(Checker.DefEq.STUCK, Checker.defEq(cx, mcx, app1, app2));
            assertEquals(Checker.DefEq.STUCK, Checker.defEq(cx, mcx, app1, app3));
        }

        @Test
        @DisplayName("Infer and check with meta variables")
        void testInferCheck() throws TypeError {
            Context cx = context();
            Id m = id("m");
            Id n = id("n");
            MetaContext mcx = new MetaContext()
                .put(m, UNIV)
                .put(n, UNIV);

            assertEquals(UNIV, Checker.infer(cx, mcx, meta(m)));
            Checker.check(cx, mcx, meta(m), UNIV);

            MetaContext stuck = new MetaContext()
                .put(m, meta(n))
                .put(n, UNIV);
            assertThrows(TypeError.class, () -> Checker.check(cx, stuck, meta(m), UNIV));
        }
    }

    static final class MetaContext implements MContextR {
        MetaContext put(Id id, Term type) {
            entries.put(id, new Entry(type, null));
            return this;
        }

        MetaContext put(Id id, Term type, Term term) {
            entries.put(id, new Entry(type, term));
            return this;
        }

        @Override
        public @Nullable Entry lookup(Id id) {
            return entries.get(id);
        }

        private final Map<Id, Entry> entries = new HashMap<>();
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
