package club.doki7.adze.ch02.core;

import club.doki7.adze.ann.Closed;
import club.doki7.adze.exc.TypeError;
import club.doki7.adze.util.Pair;
import kala.collection.immutable.ImmutableSeq;
import org.jetbrains.annotations.Nullable;

import static club.doki7.adze.ann.Closed.Scope.GLOBAL;


/// Bidirectional type checker.
public final class Checker {
    /// Definitional equality result.
    ///
    /// `YES` and `NO` mean the two terms are or are not definitionally equal. `STUCK` means
    /// equality depends on an unsolved meta variable and cannot be decided yet.
    public enum DefEq {
        YES, NO, STUCK;

        public static DefEq from(boolean b) {
            return from(b, NO);
        }

        public static DefEq from(boolean b, DefEq whenFalse) {
            return b ? YES : whenFalse;
        }
    }

    /// Declares a constant with the specified `type`.
    ///
    /// Clients such as elaborators should use this method instead of {@link Context#register}.
    /// This lets the kernel type-check each client-produced term, ensuring consistency and
    /// correctness.
    ///
    /// @throws TypeError if `type` is not a well-formed type.
    /// @throws IllegalArgumentException if a constant with `name` is already registered.
    /// @see define
    public static void declare(Context cx, String name, @Closed(GLOBAL) Term type)
        throws TypeError
    {
        check(cx, MContextR.RejectMeta, type, Term.UNIV);
        cx.register(name, type);
    }

    /// Defines a constant with the specified `type` and `value`.
    ///
    /// Clients such as elaborators should use this method instead of {@link Context#register}.
    /// This lets the kernel type-check each client-produced term, ensuring consistency and
    /// correctness.
    ///
    /// @throws TypeError if `type` is not a well-formed type or `value` does not have type `type`.
    /// @throws IllegalArgumentException if a constant with `name` is already registered.
    /// @see declare
    public static void define(Context cx, String name,
                              @Closed(GLOBAL) Term type, @Closed(GLOBAL) Term value)
        throws TypeError
    {
        check(cx, MContextR.RejectMeta, type, Term.UNIV);
        check(cx, MContextR.RejectMeta, value, type);
        cx.register(name, type, value);
    }

    /// Infers the type of `term` in the context `cx`.
    ///
    /// @throws TypeError if `term` is not well-typed.
    /// @throws IllegalArgumentException if `term` violates contract, e.g., it is not locally
    ///         closed, or contains invalid constant or local variable references.
    /// @see check
    public static @Closed Term infer(Context cx, MContextR mcx, @Closed Term term)
        throws TypeError
    {
        return switch (term) {
            // ---------------    -------------------------------
            // Γ ⊢ Type ⇒ Type    The type of Type is still Type.
            case Term.Univ _ -> term;

            // name : A ∈ Γ    If the context binds name with type A,
            // ------------    ---------------------------------------
            // Γ ⊢ name ⇒ A    then the type of name is inferred as A.
            case Term.Const(String name, _) -> {
                @Nullable Context.Builtin builtin = cx.lookupBuiltin(name);
                if (builtin != null) {
                    yield builtin.type();
                }
                yield cx.expectConst(name).type();
            }
            case Term.Local(Term.Id id, _) -> cx.expectLocal(id).type();

            // ?m : A ∈ M    If the meta context binds ?m with type A,
            // ----------    --------------------------------------
            // Γ ⊢ ?m ⇒ A    then the type of ?m is inferred as A.
            case Term.Meta(Term.Id id, _) -> mcx.expect(id).type();

            // Γ ⊢ f ⇒ ∀(x : A). B      (1) If f is inferred to have type ∀(x : A). B,
            // Γ ⊢ a ⇐ A                (2) and a can be checked against A,
            // ---------------------        --------------------------------------------
            // Γ ⊢ f a ⇒ B[x := a]          then f a is inferred to have type B[x := a].
            case Term.App(Term func, ImmutableSeq<Term> args, _) -> {
                Term funcType = Reduce.whnf(cx, mcx, infer(cx, mcx, func)); // (1)
                int index = 0;
                while (funcType instanceof Term.Pi pi && index < args.size()) {
                    Term arg = args.get(index);
                    check(cx, mcx, arg, pi.type()); // (2)
                    funcType = Reduce.whnf(cx, mcx, Reduce.inst(pi, arg));
                    index++;
                }

                if (index < args.size()) {
                    throw TypeError.make(args.get(index).loc(),
                                         "Cannot apply %s to %d more argument(s)",
                                         funcType, args.size() - index);
                }
                yield funcType;
            }

            // Γ        ⊢ A ⇐ Type              (1) If A is checked to be a well-formed type,
            // Γ, x : A ⊢ b ⇒ B                 (2) and when x : A is added to the context,
            //                                      b is inferred to have a well-formed type B,
            // -----------------------------        -------------------------------------------
            // Γ ⊢ λ(x : A). b ⇒ ∀(x : A). B        then the lambda abstraction λ(x : A). b
            //                                      is inferred to have type ∀(x : A). B.
            case Term.Lam lam -> {
                check(cx, mcx, lam.type(), Term.UNIV); // (1)
                Term.Id name = Term.id(lam.varName());
                cx = cx.fork().register(name, lam.type());
                Term bodyType = Reduce.close(infer(cx, mcx, Reduce.open(lam, name)), name); // (2)
                yield Term.pi(lam.varName(), lam.type(), bodyType, lam.loc());
            }

            // Γ        ⊢ A ⇐ Type       (1) If A is checked to be a well-formed type,
            // Γ, x : A ⊢ B ⇐ Type       (2) and when x : A is added to the context,
            //                               B is checked to be a well-formed type,
            // ----------------------        --------------------------------------------
            // Γ ⊢ ∀(x : A). B ⇒ Type        then the dependent function type ∀(x : A). B
            //                               is inferred to be a well-formed type.
            case Term.Pi pi -> {
                check(cx, mcx, pi.type(), Term.UNIV); // (1)
                Term.Id name = Term.id(pi.varName());
                cx = cx.fork().register(name, pi.type());
                check(cx, mcx, Reduce.open(pi, name), Term.UNIV); // (2)
                yield Term.UNIV;
            }
            case Term.Bound _ ->
                throw new IllegalArgumentException("Bound variable in @Closed term: " + term);
        };
    }

    /// Check that `term` has the specified `type` in the context `cx`.
    ///
    /// @throws TypeError if `term` or `type` is not well-formed, or `term` does not have `type`.
    /// @throws IllegalArgumentException if `term` violates contract, e.g., it is not locally
    ///         closed, or contains invalid constant or local variable references.
    /// @see infer
    public static void check(Context cx, MContextR mcx, @Closed Term term, @Closed Term type)
        throws TypeError
    {
        // Γ ⊢ t ⇒ A    If t is inferred to have type A,
        // ---------    --------------------------------
        // Γ ⊢ t ⇐ A    then t can be checked against A.
        Term actualType = infer(cx, mcx, term);
        switch (defEq(cx, mcx, actualType, type)) {
            case YES -> {}
            case STUCK ->
                throw TypeError.make(term.loc(),
                                     "Cannot decide definitional equality: expected %s, got %s "
                                     + "(unsolved meta variables)", type, actualType);
            case NO -> {
                TypeError err = TypeError.make(term.loc(), "Type mismatch: expected %s, got %s",
                                               type, actualType);
                try {
                    check(cx, mcx, type, Term.UNIV);
                } catch (TypeError e) {
                    err.addTrace(type.loc(),
                                 "In fact, the expected type is not a well-formed type. "
                                 + "This can be an implementation bug.");
                    err.addTrace(e.loc(), "When checking %s against Type: %s",
                                 type, e.getMessage());
                }
                throw err;
            }
        }
    }

    /// Check the definitional equality of two terms in a context using WHNF, with respect to
    /// η-expansion.
    ///
    /// Returns {@link DefEq#STUCK} when equality depends on an unsolved meta variable.
    public static DefEq defEq(Context cx, MContextR mcx, @Closed Term term1, @Closed Term term2) {
        term1 = Reduce.whnf(cx, mcx, term1);
        term2 = Reduce.whnf(cx, mcx, term2);

        if (term1 instanceof Term.Bound || term2 instanceof Term.Bound) {
            throw new IllegalArgumentException("Bound variable in @Closed term");
        }

        if (isMetaHeaded(term1) || isMetaHeaded(term2)) {
            return defEqMetaHeaded(cx, mcx, term1, term2);
        }

        return switch (Pair.of(term1, term2)) {
            case Pair(Term.Univ _, Term.Univ _) -> DefEq.YES;
            case Pair(Term.NamedVar var1, Term.NamedVar var2) -> {
                yield DefEq.from(var1.equals(var2));
            }
            case Pair(Term.App(Term func1, ImmutableSeq<Term> spine1, _),
                      Term.App(Term func2, ImmutableSeq<Term> spine2, _)) -> {
                if (spine1.size() != spine2.size()) {
                    yield DefEq.NO;
                }

                DefEq result = defEq(cx, mcx, func1, func2);
                if (result == DefEq.NO) {
                    yield DefEq.NO;
                }

                for (int i = 0; i < spine1.size(); i++) {
                    DefEq argResult = defEq(cx, mcx, spine1.get(i), spine2.get(i));
                    if (argResult == DefEq.NO) {
                        yield DefEq.NO;
                    }
                    else if (argResult == DefEq.STUCK) {
                        result = DefEq.STUCK;
                    }
                }
                yield result;
            }
            case Pair(Term.Binder<?> binder1, Term.Binder<?> binder2) -> {
                if (binder1.getClass() != binder2.getClass()) {
                    yield DefEq.NO;
                }

                DefEq typeResult = defEq(cx, mcx, binder1.type(), binder2.type());
                if (typeResult == DefEq.NO) {
                    yield DefEq.NO;
                }

                Term.Id var = Term.id(binder1.varName());
                Context cxBody = cx.fork().register(var, binder1.type());
                DefEq bodyResult = defEq(cxBody, mcx,
                                         Reduce.open(binder1, var), Reduce.open(binder2, var));
                if (bodyResult == DefEq.NO) {
                    yield DefEq.NO;
                }
                yield typeResult == DefEq.STUCK || bodyResult == DefEq.STUCK
                    ? DefEq.STUCK
                    : DefEq.YES;
            }
            case Pair(Term.Lam lam, Term other) -> {
                // There are cases that one term is a lambda and the other is not, but they are
                // still definitionally equal. For example:
                //
                //   λx. f x ≟ f  (type annotation omitted for brevity)
                //
                // obviously holds, but previous Lam-Lam case branch does not cover it. To handle
                // this, we open the body of the lambda with a fresh free variable, and apply the
                // other term to the same variable:
                //
                //   open(λx. f x, v) ↝ f v
                //   apply(f, v)      ↝ f v
                //
                // Then it's obvious that:
                //
                //   whnf(f v) = whnf(f v)
                //
                // And we know that the equation holds. And taking another example that two terms
                // are not definitionally equal:
                //
                //   λx. f x x ≟ f
                //
                // We'll see after opening and applying:
                //
                //   open(λx. f x x, v) ↝ f v v
                //   apply(f, v)        ↝ f v
                //
                // Then it's obvious that:
                //
                //   whnf(f v v) ≠ whnf(f v)
                //
                // And the equation does not hold.
                Term.Id var = Term.id(lam.varName());
                Context cxBody = cx.fork().register(var, lam.type());
                yield defEq(cxBody, mcx,
                            Reduce.open(lam, var),
                            Term.app(other, Term.local(var, other.loc()), other.loc()));
            }
            case Pair(Term other, Term.Lam lam) -> defEq(cx, mcx, lam, other);
            default -> DefEq.NO;
        };
    }

    private static boolean isMetaHeaded(Term term) {
        return term instanceof Term.Meta || term instanceof Term.App(Term.Meta _, _, _);
    }

    private static DefEq defEqMetaHeaded(Context cx, MContextR mcx,
                                         @Closed Term term1, @Closed Term term2) {
        // Case 1: ?m₁ ≟ ?m₂
        if (term1 instanceof Term.Meta(Term.Id id1, _)
            && term2 instanceof Term.Meta(Term.Id id2, _))
        {
            return DefEq.from(id1 == id2, DefEq.STUCK);
        }

        // Case 2: ?m a₁ ... aₙ ≟ ?m b₁ ... bₙ
        if (term1 instanceof Term.App(Term.Meta(Term.Id id1, _), ImmutableSeq<Term> spine1, _)
            && term2 instanceof Term.App(Term.Meta(Term.Id id2, _), ImmutableSeq<Term> spine2, _)
            && id1 == id2
            && spine1.size() == spine2.size())
        {
            for (int i = 0; i < spine1.size(); i++) {
                if (defEq(cx, mcx, spine1.get(i), spine2.get(i)) != DefEq.YES) {
                    // Look at this branch. Taking the following example:
                    //
                    //   ?m a b c ≟ ?m a b d
                    //
                    // At the first glance it may look like the two terms are not equal for sure,
                    // since c ≠ d. But the unresolved meta variable ?m may change the situation.
                    // For example, if ?m is solved to
                    //
                    //   ?m x y z = C  (or: ?m = λx y z. C, where x, y, z ∉ C)
                    //
                    // then we have
                    //
                    //   ?m a b c = C
                    //   ?m a b d = C
                    //
                    // so in such cases, we should conclude with "stuck" instead of "no".
                    return DefEq.STUCK;
                }
            }
            return DefEq.YES;
        }

        // Other cases, such as ?m a₁ ... aₙ ≟ ?n b₁ ... bₘ, where ?m ≠ ?n or n ≠ m. Too little
        // intel available, conclude with "stuck".
        return DefEq.STUCK;
    }

    private Checker() {
        throw new AssertionError("No " + Checker.class.getCanonicalName() + "instances");
    }
}
