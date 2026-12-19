package adze.ch02.core;

import adze.ann.Closed;
import adze.util.SourceLoc;
import kala.collection.Collection;
import kala.collection.immutable.ImmutableSeq;
import org.jetbrains.annotations.Nullable;

import static adze.ann.Closed.Scope.GLOBAL;


/// The built-in types, constructors and eliminators, installed into a {@link Context}.
public final class Builtins {
    /// Installs the built-in types, constructors and eliminators into `cx`.
    public static void install(Context cx) {
        cx.register("Nat", NAT_TYPE)
            .register("zero", ZERO_TYPE)
            .register("suc", SUC_TYPE)
            .register("nat_elim", NatElim.NAT_ELIM)
            .register("Vec", VEC_TYPE)
            .register("vnil", NIL_TYPE)
            .register("vcons", CONS_TYPE)
            .register("vec_elim", VecElim.VEC_ELIM)
            .register("Eq", EQ_TYPE)
            .register("refl", REFL_TYPE)
            .register("J", EqElim.J);
    }

    public static final SourceLoc LOC = SourceLoc.of("<builtins>", 0, 1, 1);
    public static final Term.Univ UNIV = Term.univ(LOC);

    public static final Term.Const NAT = konst("Nat");
    public static final Term.Const ZERO = konst("zero");
    public static final Term.Const SUC = konst("suc");
    public static final Term.Const VEC = konst("Vec");
    public static final Term.Const VNIL = konst("vnil");
    public static final Term.Const VCONS = konst("vcons");
    public static final Term.Const EQ = konst("Eq");
    public static final Term.Const REFL = konst("refl");
    public static final Term.Const NAT_ELIM = konst("nat_elim");
    public static final Term.Const VEC_ELIM = konst("vec_elim");
    public static final Term.Const J = konst("J");

    public static final Collection<Term.Const> BUILTIN_CONSTANTS =
        ImmutableSeq.of(NAT, ZERO, SUC, VEC, VNIL, VCONS, EQ, REFL, NAT_ELIM, VEC_ELIM, J);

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

    /// Type of natural number `Nat`.
    ///
    /// Formation rule:
    ///
    /// ```text
    /// --------------    --------------------------
    /// Γ ⊢ Nat : Type    Nat is a well-formed type.
    /// ```
    ///
    /// Pseudocode:
    ///
    /// ```rocq
    /// Nat : Type.
    /// ```
    private static final @Closed(GLOBAL) Term NAT_TYPE;

    /// Type of `Nat`'s constructor `zero`.
    ///
    /// Introduction rule:
    ///
    /// ```text
    /// --------------    --------------
    /// Γ ⊢ zero : Nat    zero is a Nat.
    /// ```
    ///
    /// Pseudocode:
    ///
    /// ```rocq
    /// zero : Nat.
    /// ```
    private static final @Closed(GLOBAL) Term ZERO_TYPE;

    /// Type of `Nat`'s constructor `suc`.
    ///
    /// Introduction rule:
    ///
    /// ```text
    /// Γ ⊢ n : Nat        If n is a Nat,
    /// ---------------    --------------------
    /// Γ ⊢ suc n : Nat    then suc n is a Nat.
    /// ```
    ///
    /// Pseudocode:
    ///
    /// ```rocq
    /// suc : Nat -> Nat.
    /// ```
    private static final @Closed(GLOBAL) Term SUC_TYPE;

    /// Type of dependent vector `Vec`.
    ///
    /// Formation rule:
    ///
    /// ```text
    /// Γ ⊢ A : Type            (1) If A is a well-formed type,
    /// Γ ⊢ n : Nat             (2) and n is a natural number,
    /// ------------------          -----------------------------------
    /// Γ ⊢ Vec A n : Type          then Vec A n is a well-formed type.
    /// ```
    ///
    /// Pseudocode:
    ///
    /// ```rocq
    /// Vec : Type -> Nat -> Type.
    /// ```
    private static final @Closed(GLOBAL) Term VEC_TYPE;

    /// Type of `Vec`'s constructor `vnil`.
    ///
    /// Introduction rule:
    ///
    /// ```text
    /// Γ ⊢ A : Type                 If A is a well-formed type,
    /// -----------------------      ---------------------------------------
    /// Γ ⊢ vnil A : Vec A zero      then vnil A is a vector of length zero.
    /// ```
    ///
    /// Pseudocode:
    ///
    /// ```rocq
    /// vnil : forall (A : Type), Vec A zero.
    /// ```
    private static final @Closed(GLOBAL) Term NIL_TYPE;

    /// Type of `Vec`'s constructor `vcons`.
    ///
    /// Introduction rule:
    ///
    /// ```text
    /// Γ ⊢ A : Type                            (1) If A is a well-formed type,
    /// Γ ⊢ n : Nat                             (2) and n is a natural number,
    /// Γ ⊢ a : A                               (3) and a has type A,
    /// Γ ⊢ xs : Vec A n                        (4) and xs has type Vec A n,
    /// ----------------------------------          -------------------------------------------
    /// Γ ⊢ vcons A n a xs : Vec A (suc n)          then vcons A n a xs has type Vec A (suc n).
    /// ```
    ///
    /// Pseudocode:
    ///
    /// ```rocq
    /// vcons : forall (A : Type) (n : Nat),
    ///         A -> Vec A n -> Vec A (suc n).
    /// ```
    private static final @Closed(GLOBAL) Term CONS_TYPE;

    /// Type of equality `Eq`.
    ///
    /// Formation rule:
    ///
    /// ```text
    /// Γ ⊢ A : Type           (1) If A is a well-formed type,
    /// Γ ⊢ x : A              (2) and x has type A,
    /// Γ ⊢ y : A              (3) and y has type A,
    /// -------------------        ------------------------------------
    /// Γ ⊢ Eq A x y : Type        then Eq A x y is a well-formed type.
    /// ```
    ///
    /// Pseudocode:
    ///
    /// ```rocq
    /// Eq : forall (A : Type), A -> A -> Type.
    /// ```
    private static final @Closed(GLOBAL) Term EQ_TYPE;

    /// Type of `Eq`'s constructor `refl`.
    ///
    /// Introduction rule:
    ///
    /// ```text
    /// Γ ⊢ A : Type               (1) If A is a well-formed type,
    /// Γ ⊢ x : A                  (2) and x has type A,
    /// -----------------------        --------------------------------
    /// Γ ⊢ refl A x : Eq A x x        then refl A x has type Eq A x x.
    /// ```
    ///
    /// Pseudocode:
    ///
    /// ```rocq
    /// refl : forall (A : Type) (x : A), Eq A x x.
    /// ```
    private static final @Closed(GLOBAL) Term REFL_TYPE;

    static {
        NAT_TYPE = UNIV;

        ZERO_TYPE = konst("Nat");

        SUC_TYPE = pi("n", NAT, NAT);

        VEC_TYPE = pi("A", UNIV, pi("n", NAT, UNIV));

        NIL_TYPE = pi("A", UNIV, app(VEC, bound(0), ZERO));

        Term vecAn = app(VEC, bound(2), bound(1));
        Term vecASucN = app(VEC, bound(3), app(SUC, bound(2)));
        CONS_TYPE = pi("A", UNIV,
                       pi("n", NAT,
                          pi("a", bound(1),
                             pi("xs", vecAn, vecASucN))));

        EQ_TYPE = pi("A", UNIV,
                     pi("x", bound(0),
                        pi("y", bound(1), UNIV)));
        REFL_TYPE = pi("A", UNIV,
                        pi("x", bound(0),
                           app(EQ, bound(1), bound(0), bound(0))));
    }

    private enum NatElim implements Context.Builtin {
        NAT_ELIM;

        /// Elimination rule:
        ///
        /// ```text
        /// Γ ⊢ m : Nat -> Type                         (1) If m is a motive over Nat,
        /// Γ ⊢ base : m zero                           (2) and base handles zero,
        /// Γ, n : Nat ⊢ step n : m n -> m (suc n)      (3) and step handles successors,
        /// Γ ⊢ n : Nat                                 (4) and n is a natural number,
        /// --------------------------------------          ----------------------------------------
        /// Γ ⊢ nat_elim m base step n : m n                then nat_elim m base step n has type
        ///                                                 m n.
        /// ```
        ///
        /// Pseudocode:
        ///
        /// ```rocq
        /// nat_elim : forall (m : Nat -> Type),
        ///            m zero ->
        ///            (forall (n : Nat), m n -> m (suc n)) ->
        ///            forall (n : Nat), m n.
        /// ```
        @Override
        public @Closed(GLOBAL) Term type() {
            return TYPE;
        }

        @Override
        public int arity() {
            return 4;
        }

        /// Computation rule:
        ///
        /// ```rocq
        /// nat_elim m base step n :=
        ///   match n with
        ///   | zero => base
        ///   | suc n' => step n' (nat_elim m base step n')
        ///   end.
        /// ```
        @Override
        public @Nullable @Closed Term reduce(Context cx, MContextR mcx, Term.Const head,
                                             ImmutableSeq<Term> args) {
            Term m = args.get(0);
            Term base = args.get(1);
            Term step = args.get(2);
            Term n = args.get(3);

            return switch (Reduce.whnf(cx, mcx, n)) {
                case Term.Const(String name, _) when name.equals("zero") -> base;
                case Term.App(Term.Const(String name, _), ImmutableSeq<Term> spine, _)
                    when name.equals("suc") && spine.size() == 1 -> {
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
            Term mSucN = app(bound(3), app(SUC, bound(1)));
            Term step = pi("n", NAT, pi("_", mN, mSucN));
            Term result = app(bound(3), bound(0));

            TYPE = pi("m", motive,
                       pi("base", base,
                          pi("step", step,
                             pi("n", NAT, result))));
        }
    }

    private enum VecElim implements Context.Builtin {
        VEC_ELIM;

        /// Elimination rule:
        ///
        /// ```text
        /// Γ ⊢ A : Type                                  (1) If A is a well-formed type,
        /// Γ ⊢ P : ∀(n : Nat). Vec A n -> Type           (2) and P is a motive over Vec A,
        /// Γ ⊢ base : P zero (vnil A)                    (3) and base handles vnil,
        /// Γ, n : Nat, xs : Vec A n, a : A ⊢ step :      (4) and step handles vcons,
        ///     P n xs -> P (suc n) (vcons A n a xs)
        /// Γ ⊢ n : Nat                                   (5) and n is a natural number,
        /// Γ ⊢ xs : Vec A n                              (6) and xs has type Vec A n,
        /// ----------------------------------------          ------------------------------------
        /// Γ ⊢ vec_elim A P base step n xs : P n xs          then vec_elim A P base step n xs has
        ///                                                   type P n xs.
        /// ```
        ///
        /// Pseudocode:
        ///
        /// ```rocq
        /// vec_elim : forall (A : Type),
        ///            forall (P : forall (n : Nat), Vec A n -> Type),
        ///            P zero (vnil A) ->
        ///            (forall (n : Nat) (xs : Vec A n) (a : A),
        ///              P n xs -> P (suc n) (vcons A n a xs)) ->
        ///            forall (n : Nat) (xs : Vec A n), P n xs.
        /// ```
        @Override
        public @Closed(GLOBAL) Term type() {
            return TYPE;
        }

        @Override
        public int arity() {
            return 6;
        }

        /// Computation rule:
        ///
        /// ```rocq
        /// vec_elim A P base step n xs :=
        ///   match n, xs with
        ///   | zero, vnil _ => base
        ///   | suc n', vcons _ _ a xs' =>
        ///       step n' xs' a (vec_elim A P base step n' xs')
        ///   end.
        /// ```
        @Override
        public @Nullable @Closed Term reduce(Context cx, MContextR mcx, Term.Const head,
                                             ImmutableSeq<Term> args) {
            Term a = args.get(0);
            Term motive = args.get(1);
            Term base = args.get(2);
            Term step = args.get(3);
            Term length = Reduce.whnf(cx, mcx, args.get(4));
            Term vector = Reduce.whnf(cx, mcx, args.get(5));

            if (length instanceof Term.Const(String name, _) && name.equals("zero")) {
                return vector instanceof Term.App(Term.Const(String name1, _),
                                                  ImmutableSeq<Term> vectorArgs, _)
                       && name1.equals("vnil") && vectorArgs.size() == 1
                    ? base
                    : null;
            }
            if (!(length instanceof Term.App(Term.Const(String name, _),
                                             ImmutableSeq<Term> lengthArgs, _))
                || !name.equals("suc") || lengthArgs.size() != 1)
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
                                      ImmutableSeq.of(a, motive, base, step, predecessor, tail),
                                      loc);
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
                                        app(SUC, bound(3)),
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

        /// Elimination rule:
        ///
        /// ```text
        /// Γ ⊢ A : Type                               (1) If A is a well-formed type,
        /// Γ ⊢ x : A                                  (2) and x has type A,
        /// Γ, y : A, q : Eq A x y ⊢ P y q : Type      (3) and P is a motive over equality,
        /// Γ ⊢ p : P x (refl A x)                     (4) and p handles reflexivity,
        /// Γ ⊢ y : A                                  (5) and y has type A,
        /// Γ ⊢ q : Eq A x y                           (6) and q is a proof of Eq A x y,
        /// -------------------------------------          ------------------------------------
        /// Γ ⊢ J A x P p y q : P y q                      then J A x P p y q has type P y q.
        /// ```
        ///
        /// Pseudocode:
        ///
        /// ```rocq
        /// J : forall (A : Type) (x : A),
        ///     forall (P : forall (y : A), Eq A x y -> Type),
        ///     P x (refl A x) ->
        ///     forall (y : A) (q : Eq A x y), P y q.
        /// ```
        @Override
        public @Closed(GLOBAL) Term type() {
            return TYPE;
        }

        @Override
        public int arity() {
            return 6;
        }

        /// Computation rule:
        ///
        /// ```rocq
        /// J A x P p y q :=
        ///   match q with
        ///   | refl _ _ => p
        ///   end.
        /// ```
        @Override
        public @Nullable @Closed Term reduce(Context cx, MContextR mcx, Term.Const head,
                                             ImmutableSeq<Term> args) {
            Term proof = Reduce.whnf(cx, mcx, args.get(5));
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
