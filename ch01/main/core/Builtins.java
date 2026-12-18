package club.doki7.adze.ch01.core;

import club.doki7.adze.ann.Closed;
import club.doki7.adze.util.SourceLoc;
import kala.collection.immutable.ImmutableSeq;
import org.jetbrains.annotations.Nullable;

import static club.doki7.adze.ann.Closed.Scope.GLOBAL;


public final class Builtins {
    /// ```coq
    /// Nat : Type.
    /// zero : Nat.
    /// succ : Nat -> Nat.
    /// ```
    public static void install(Context cx) {
        cx.register("Nat", NAT_TYPE)
            .register("zero", ZERO_TYPE)
            .register("succ", SUCC_TYPE)
            .register("nat_elim", NatElim.NAT_ELIM)
            .register("Vec", VEC_TYPE)
            .register("vnil", NIL_TYPE)
            .register("vcons", CONS_TYPE)
            .register("vec_elim", VecElim.VEC_ELIM)
            .register("Eq", EQ_TYPE)
            .register("refl", REFL_TYPE)
            .register("J", EqElim.J);
    }

    private Builtins() {
        throw new AssertionError("No " + Builtins.class.getCanonicalName() + " instances");
    }

    private static Term.Const konst(String name) {
        return Term.konst(name, LOC);
    }

    private static Term bound(int index) {
        return Term.bound(index, LOC);
    }

    private static Term app(Term func, Term... args) {
        return Term.app(func, ImmutableSeq.of(args), LOC);
    }

    private static Term pi(String name, Term type, Term body) {
        return Term.pi(name, type, body, LOC);
    }

    private static final SourceLoc LOC = SourceLoc.of("<builtins>", 0, 1, 1);
    private static final Term.Univ UNIV = Term.univ(LOC);

    private static final Term.Const NAT = konst("Nat");
    private static final Term.Const ZERO = konst("zero");
    private static final Term.Const SUCC = konst("succ");
    private static final Term.Const VEC = konst("Vec");
    private static final Term.Const VNIL = konst("vnil");
    private static final Term.Const VCONS = konst("vcons");
    private static final Term.Const EQ = konst("Eq");
    private static final Term.Const REFL = konst("refl");
    private static final Term.Const NAT_ELIM = konst("nat_elim");
    private static final Term.Const VEC_ELIM = konst("vec_elim");

    /// ```coq
    /// Nat : Type.
    /// ```
    private static final @Closed(GLOBAL) Term NAT_TYPE;

    /// ```coq
    /// zero : Nat.
    /// ```
    private static final @Closed(GLOBAL) Term ZERO_TYPE;

    /// ```coq
    /// succ : Nat -> Nat.
    /// ```
    private static final @Closed(GLOBAL) Term SUCC_TYPE;

    /// ```coq
    /// Vec : Type -> Nat -> Type.
    /// ```
    private static final @Closed(GLOBAL) Term VEC_TYPE;

    /// ```coq
    /// vnil : forall (A : Type), Vec A zero.
    /// ```
    private static final @Closed(GLOBAL) Term NIL_TYPE;

    /// ```coq
    /// vcons : forall (A : Type) (n : Nat),
    ///         A -> Vec A n -> Vec A (succ n).
    /// ```
    private static final @Closed(GLOBAL) Term CONS_TYPE;

    /// ```coq
    /// Eq : forall (A : Type), A -> A -> Type.
    /// ```
    private static final @Closed(GLOBAL) Term EQ_TYPE;

    /// ```coq
    /// refl : forall (A : Type) (x : A), Eq A x x.
    /// ```
    private static final @Closed(GLOBAL) Term REFL_TYPE;

    static {
        NAT_TYPE = UNIV;

        ZERO_TYPE = konst("Nat");

        SUCC_TYPE = pi("n", NAT, NAT);

        VEC_TYPE = pi("A", UNIV, pi("n", NAT, UNIV));

        NIL_TYPE = pi("A", UNIV, app(VEC, bound(0), ZERO));

        Term vecAn = app(VEC, bound(2), bound(1));
        Term vecASuccN = app(VEC, bound(3), app(SUCC, bound(2)));
        CONS_TYPE = pi("A", UNIV,
                       pi("n", NAT,
                          pi("a", bound(1),
                             pi("xs", vecAn, vecASuccN))));

        EQ_TYPE = pi("A", UNIV,
                     pi("x", bound(0),
                        pi("y", bound(1), UNIV)));
        REFL_TYPE = pi("A", UNIV,
                        pi("x", bound(0),
                           app(EQ, bound(1), bound(0), bound(0))));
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
        public @Nullable @Closed Term reduce(Context cx, Term.Const head, ImmutableSeq<Term> args) {
            Term m = args.get(0);
            Term base = args.get(1);
            Term step = args.get(2);
            Term n = args.get(3);

            return switch (Reduce.whnf(cx, n)) {
                case Term.Const(String name, _) when name.equals("zero") -> base;
                case Term.App(Term.Const(String name, _), ImmutableSeq<Term> spine, _)
                    when name.equals("succ") && spine.size() == 1 -> {
                    Term pred = spine.get(0);
                    SourceLoc loc = head.loc();
                    Term rec = Term.app(Builtins.NAT_ELIM,
                                        ImmutableSeq.of(m, base, step, pred), loc);
                    yield Term.app(step, ImmutableSeq.of(pred, rec), loc);
                }
                default -> null;
            };
        }

        private static final @Closed(GLOBAL) Term TYPE;

        static {
            Term motive = pi("_", NAT, UNIV);
            Term base = app(bound(0), ZERO);
            Term mN = app(bound(2), bound(0));
            Term mSuccN = app(bound(3), app(SUCC, bound(1)));
            Term step = pi("n", NAT, pi("_", mN, mSuccN));
            Term result = app(bound(3), bound(0));

            TYPE = pi("m", motive,
                       pi("base", base,
                          pi("step", step,
                             pi("n", NAT, result))));
        }
    }

    private enum VecElim implements Context.Builtin {
        VEC_ELIM;

        /// ```coq
        /// vec_elim : ∀(A : Type),
        ///            ∀(P : ∀(n : Nat), Vec A n -> Type),
        ///            P zero (vnil A),
        ///            ∀(n : Nat), ∀(xs : Vec A n), ∀(a : A),
        ///            P n xs -> P (succ n) (vcons A n a xs),
        ///            ∀(n : Nat), ∀(xs : Vec A n), P n xs
        /// ```
        @Override
        public @Closed(GLOBAL) Term type() {
            return TYPE;
        }

        @Override
        public int arity() {
            return 6;
        }

        /// ```coq
        /// vec_elim A P base step n xs :=
        ///   match n, xs with
        ///   | zero, vnil _ => base
        ///   | succ n', vcons _ _ a xs' =>
        ///       step n' xs' a (vec_elim A P base step n' xs')
        ///   end.
        /// ```
        @Override
        public @Nullable @Closed Term reduce(Context cx, Term.Const head, ImmutableSeq<Term> args) {
            Term a = args.get(0);
            Term motive = args.get(1);
            Term base = args.get(2);
            Term step = args.get(3);
            Term length = Reduce.whnf(cx, args.get(4));
            Term vector = Reduce.whnf(cx, args.get(5));

            if (length instanceof Term.Const(String name, _) && name.equals("zero")) {
                return vector instanceof Term.App(Term.Const(String name1, _),
                                                  ImmutableSeq<Term> vectorArgs, _)
                       && name1.equals("vnil") && vectorArgs.size() == 1
                    ? base
                    : null;
            }
            if (!(length instanceof Term.App(Term.Const(String name, _),
                                             ImmutableSeq<Term> lengthArgs, _))
                || !name.equals("succ") || lengthArgs.size() != 1)
            {
                return null;
            }
            if (!(vector instanceof Term.App(Term.Const(String vectorName, _),
                                              ImmutableSeq<Term> vectorArgs, _))
                || !vectorName.equals("vcons") || vectorArgs.size() != 4)
            {
                return null;
            }

            Term predecessor = lengthArgs.get(0);
            Term element = vectorArgs.get(2);
            Term tail = vectorArgs.get(3);
            SourceLoc loc = head.loc();
            Term recursive = Term.app(Builtins.VEC_ELIM,
                                      ImmutableSeq.of(a, motive, base, step, predecessor, tail), loc);
            return Term.app(step, ImmutableSeq.of(predecessor, tail, element, recursive), loc);
        }

        private static final @Closed(GLOBAL) Term TYPE;

        static {
            Term motive = pi("n", NAT,
                             pi("xs", app(VEC, bound(1), bound(0)), UNIV));
            Term base = app(bound(0), ZERO, app(VNIL, bound(1)));
            Term step = pi("n", NAT,
                           pi("xs", app(VEC, bound(3), bound(0)),
                              pi("a", bound(4),
                                 pi("_", app(bound(4), bound(2), bound(1)),
                                    app(bound(5),
                                        app(SUCC, bound(3)),
                                        app(VCONS, bound(6), bound(3),
                                            bound(1), bound(2)))))));
            Term vectorType = app(VEC, bound(4), bound(0));
            Term result = app(bound(4), bound(1), bound(0));

            TYPE = pi("A", UNIV,
                       pi("P", motive,
                          pi("base", base,
                             pi("step", step,
                                pi("n", NAT,
                                   pi("xs", vectorType, result))))));
        }
    }

    private enum EqElim implements Context.Builtin {
        J;

        /// ```coq
        /// J : ∀(A : Type), ∀(x : A),
        ///     ∀(P : ∀(y : A), Eq A x y -> Type),
        ///     P x (refl A x),
        ///     ∀(y : A), ∀(q : Eq A x y), P y q
        /// ```
        @Override
        public @Closed(GLOBAL) Term type() {
            return TYPE;
        }

        @Override
        public int arity() {
            return 6;
        }

        /// ```coq
        /// J A x P p y q :=
        ///   match q with
        ///   | refl _ _ => p
        ///   end.
        /// ```
        @Override
        public @Nullable @Closed Term reduce(Context cx, Term.Const head, ImmutableSeq<Term> args) {
            Term proof = Reduce.whnf(cx, args.get(5));
            if (proof instanceof Term.App(Term.Const(String name, _),
                                          ImmutableSeq<Term> proofArgs, _)
                && name.equals("refl") && proofArgs.size() == 2)
            {
                return args.get(3);
            }
            return null;
        }

        private static final @Closed(GLOBAL) Term TYPE;

        static {
            Term motive = pi("y", bound(1),
                             pi("q", app(EQ, bound(2), bound(1), bound(0)), UNIV));
            Term base = app(bound(0), bound(1), app(REFL, bound(2), bound(1)));
            Term proofType = app(EQ, bound(4), bound(3), bound(0));
            Term result = app(bound(3), bound(1), bound(0));

            TYPE = pi("A", UNIV,
                       pi("x", bound(0),
                          pi("P", motive,
                             pi("p", base,
                                pi("y", bound(3),
                                   pi("q", proofType, result))))));
        }
    }
}
