package club.doki7.adze.ch01.core;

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
    /// The current {@link DefEq} `enum` is not very funny yet, but we'll add a third member in the
    /// next part.
    public enum DefEq {
        YES, NO;

        public static DefEq from(boolean b) {
            return b ? YES : NO;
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
        check(cx, type, Term.UNIV);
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
        check(cx, type, Term.UNIV);
        check(cx, value, type);
        cx.register(name, type, value);
    }

    /// Infers the type of `term` in the context `cx`.
    ///
    /// @throws TypeError if `term` is not well-typed.
    /// @throws IllegalArgumentException if `term` violates contract, e.g., it is not locally
    ///         closed, or contains invalid constant or local variable references.
    /// @see check
    public static @Closed Term infer(Context cx, @Closed Term term) throws TypeError {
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
            case Term.Local(Term.LocalId id, _) -> cx.expectLocal(id).type();

            // Γ ⊢ f ⇒ ∀(x : A). B      (1) If f is inferred to have type ∀(x : A). B,
            // Γ ⊢ a ⇐ A                (2) and a can be checked against A,
            // ---------------------        --------------------------------------------
            // Γ ⊢ f a ⇒ B[x := a]          then f a is inferred to have type B[x := a].
            case Term.App(Term func, ImmutableSeq<Term> args, _) -> {
                Term funcType = Reduce.whnf(cx, infer(cx, func)); // (1)
                int index = 0;
                while (funcType instanceof Term.Pi(_, Term type, Term body, _)
                       && index < args.size())
                {
                    Term arg = args.get(index);
                    check(cx, arg, type); // (2)
                    funcType = Reduce.whnf(cx, Reduce.inst(body, arg));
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
            case Term.Lam(String varName, Term type, Term body, _) -> {
                check(cx, type, Term.UNIV); // (1)
                Term.LocalId name = Term.localId(varName);
                cx = cx.fork().register(name, type);
                Term bodyType = Reduce.close(infer(cx, Reduce.open(body, name)), name); // (2)
                yield Term.pi(varName, type, bodyType, term.loc());
            }

            // Γ        ⊢ A ⇐ Type       (1) If A is checked to be a well-formed type,
            // Γ, x : A ⊢ B ⇐ Type       (2) and when x : A is added to the context,
            //                               B is checked to be a well-formed type,
            // ----------------------        --------------------------------------------
            // Γ ⊢ ∀(x : A). B ⇒ Type        then the dependent function type ∀(x : A). B
            //                               is inferred to be a well-formed type.
            case Term.Pi(String varName, Term type, Term body, _) -> {
                check(cx, type, Term.UNIV); // (1)
                Term.LocalId name = Term.localId(varName);
                cx = cx.fork().register(name, type);
                check(cx, Reduce.open(body, name), Term.UNIV); // (2)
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
    public static void check(Context cx, @Closed Term term, @Closed Term type) throws TypeError {
        // Γ ⊢ t ⇒ A    If t is inferred to have type A,
        // ---------    --------------------------------
        // Γ ⊢ t ⇐ A    then t can be checked against A.
        Term actualType = infer(cx, term);
        if (defEq(cx, actualType, type) == DefEq.NO) {
            TypeError err = TypeError.make(term.loc(), "Type mismatch: expected %s, got %s",
                                           type, actualType);
            try {
                check(cx, type, Term.UNIV);
            } catch (TypeError e) {
                err.addTrace(type.loc(), "In fact, the expected type is not a well-formed type. "
                                         + "This can be an implementation bug.");
                err.addTrace(e.loc(), "When checking %s against Type: %s", type, e.getMessage());
            }
            throw err;
        }
    }

    /// Check the definitional equality of two terms in a context using WHNF, with respect to
    /// η-expansion.
    public static DefEq defEq(Context cx, @Closed Term term1, @Closed Term term2) {
        term1 = Reduce.whnf(cx, term1);
        term2 = Reduce.whnf(cx, term2);

        return switch (Pair.of(term1, term2)) {
            case Pair(Term.Bound _, _), Pair(_, Term.Bound _) ->
                throw new IllegalArgumentException("Bound variable in @Closed term");
            case Pair(Term.Univ _, Term.Univ _) -> DefEq.YES;
            case Pair(Term.NamedVar var1, Term.NamedVar var2) -> {
                yield DefEq.from(var1.equals(var2));
            }
            case Pair(Term.App(Term func1, ImmutableSeq<Term> spine1, _),
                      Term.App(Term func2, ImmutableSeq<Term> spine2, _)) -> {
                if (spine1.size() != spine2.size() || defEq(cx, func1, func2) == DefEq.NO) {
                    yield DefEq.NO;
                }

                for (int i = 0; i < spine1.size(); i++) {
                    if (defEq(cx, spine1.get(i), spine2.get(i)) == DefEq.NO) {
                        yield DefEq.NO;
                    }
                }

                yield DefEq.YES;
            }
            case Pair(Term.Binder<?> binder1, Term.Binder<?> binder2) -> {
                if (binder1.getClass() != binder2.getClass()) {
                    yield DefEq.NO;
                }

                if (defEq(cx, binder1.type(), binder2.type()) == DefEq.NO) {
                    yield DefEq.NO;
                }

                Term.LocalId var = Term.localId(binder1.varName());
                Context cxBody = cx.fork().register(var, binder1.type());
                yield defEq(cxBody,
                            Reduce.open(binder1.body(), var),
                            Reduce.open(binder2.body(), var));
            }
            case Pair(Term.Lam(String varName, Term type, Term body, _), Term other) -> {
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
                Term.LocalId var = Term.localId(varName);
                Context cxBody = cx.fork().register(var, type);
                yield defEq(cxBody,
                            Reduce.open(body, var),
                            Term.app(other, Term.local(var, other.loc()), other.loc()));
            }
            case Pair(Term other, Term.Lam lam) -> defEq(cx, lam, other);
            default -> DefEq.NO;
        };
    }

    private Checker() {
        throw new AssertionError("No " + Checker.class.getCanonicalName() + "instances");
    }
}
