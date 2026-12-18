package club.doki7.adze.ch01.core;

import club.doki7.adze.ann.Closed;
import club.doki7.adze.util.SourceLoc;
import kala.collection.immutable.ImmutableSeq;
import org.jetbrains.annotations.Nullable;

import static club.doki7.adze.ann.Closed.Scope.GLOBAL;


public final class Builtins {
    public static void install(Context cx) {
        Term.Const nat = Term.konst("Nat", SourceLoc.NIL);
        cx.register("Nat", Term.UNIV)
            .register("zero", nat)
            .register("succ", Term.pi("_", nat, nat, SourceLoc.NIL))
            .register("nat_elim", NatElim.NAT_ELIM);
    }

    private enum NatElim implements Context.Builtin {
        NAT_ELIM;

        /// ```coq
        /// nat_elim : ∀(m : Nat -> Type),
        ///            ∀(base : m zero),
        ///            ∀(step : ∀(n : Nat), m n -> m (succ n)),
        ///            ∀(n : Nat),
        ///            m n
        /// ```
        @Override
        public @Closed(GLOBAL) Term type() {
            return TYPE;
        }

        @Override
        public int arity() {
            return 4;
        }

        /// ```coq
        /// nat_elim m base step n := match n with
        ///   | zero => base
        ///   | succ n' => step n' (nat_elim m base step n')
        /// end.
        /// ```
        @Override
        public @Nullable @Closed Term reduce(Context cx, ImmutableSeq<Term> args) {
            Term m = args.get(0);
            Term base = args.get(1);
            Term step = args.get(2);
            Term n = args.get(3);

            return switch (Reduce.whnf(cx, n)) {
                case Term.Const(String name, _) when name.equals("zero") -> base;
                case Term.App(Term.Const(String name, _), ImmutableSeq<Term> spine, _)
                    when name.equals("succ") && spine.size() == 1 -> {
                    Term pred = spine.get(0);
                    Term rec = Term.app(Term.konst("nat_elim", SourceLoc.NIL),
                                        ImmutableSeq.of(m, base, step, pred), SourceLoc.NIL);
                    yield Term.app(step, ImmutableSeq.of(pred, rec), SourceLoc.NIL);
                }
                default -> null;
            };
        }

        private static final @Closed(GLOBAL) Term TYPE;

        static {
            SourceLoc loc = SourceLoc.NIL;
            Term.Const nat = Term.konst("Nat", loc);
            Term.Const zero = Term.konst("zero", loc);
            Term.Const succ = Term.konst("succ", loc);

            Term motive = Term.pi("_", nat, Term.UNIV, loc);
            Term base = Term.app(Term.bound(0, loc), zero, loc);
            Term mN = Term.app(Term.bound(2, loc), Term.bound(0, loc), loc);
            Term mSuccN = Term.app(Term.bound(3, loc),
                                   Term.app(succ, Term.bound(1, loc), loc), loc);
            Term step = Term.pi("n", nat, Term.pi("_", mN, mSuccN, loc), loc);
            Term result = Term.app(Term.bound(3, loc), Term.bound(0, loc), loc);

            TYPE = Term.pi("m", motive,
                           Term.pi("base", base,
                                   Term.pi("step", step,
                                           Term.pi("n", nat, result, loc), loc), loc), loc);
        }
    }

    private Builtins() {
        throw new AssertionError("No " + Builtins.class.getCanonicalName() + " instances");
    }

    static void main() {
        System.out.println(NatElim.NAT_ELIM.type());
    }
}
