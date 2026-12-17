package club.doki7.adze.ch01.core;

import club.doki7.adze.ann.Closed;
import club.doki7.adze.exc.TypeError;
import club.doki7.adze.util.Pair;
import club.doki7.adze.util.SourceLoc;
import kala.collection.immutable.ImmutableSeq;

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
            case Term.Const(String name, _) -> cx.expectConst(name).type();
            case Term.Local(Term.LocalId id, _) -> cx.expectLocal(id).type();

            // Γ ⊢ f ⇒ ∀(x : A). B      (1) If f is inferred to have type ∀(x : A). B,
            // Γ ⊢ a ⇐ A                (2) and a can be checked against A,
            // ---------------------        --------------------------------------------
            // Γ ⊢ f a ⇒ B[x := a]          then f a is inferred to have type B[x := a].
            case Term.App(Term func, ImmutableSeq<Term> args, _) -> {
                Term funcType = whnf(cx, infer(cx, func)); // (1)
                int index = 0;
                while (funcType instanceof Term.Pi(_, Term type, Term body, _)
                       && index < args.size())
                {
                    Term arg = args.get(index);
                    check(cx, arg, type); // (2)
                    funcType = whnf(cx, inst(body, arg));
                    index++;
                }

                if (index < args.size()) {
                    throw TypeError.make(args.get(index).loc(),
                                         "Cannot apply %s to %d more argument(s)", funcType, args.size() - index);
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
                Term bodyType = close(infer(cx, open(body, name)), name); // (2)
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
                check(cx, open(body, name), Term.UNIV); // (2)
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
        term1 = whnf(cx, term1);
        term2 = whnf(cx, term2);

        return switch (Pair.of(term1, term2)) {
            case Pair(Term.Univ _, Term.Univ _) -> DefEq.YES;
            case Pair(Term.Var var1, Term.Var var2) -> {
                if (var1 instanceof Term.Bound || var2 instanceof Term.Bound) {
                    throw new IllegalArgumentException("Bound variable in @Closed term");
                }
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
                yield defEq(cxBody, open(binder1.body(), var), open(binder2.body(), var));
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
                            open(body, var),
                            Term.app(other, Term.local(var, other.loc()), other.loc()));
            }
            case Pair(Term other, Term.Lam lam) -> defEq(cx, lam, other);
            default -> DefEq.NO;
        };
    }

    /// Computes the weak head normal form.
    ///
    /// A term is in weak head normal form when its irreducible head is exposed: the outermost
    /// form is a universe, a binder, or a neutral application headed by a variable that has no
    /// definition to unfold. Arguments of a neutral application and bodies of binders are left
    /// unreduced.
    ///
    /// By stopping at weak head normal form instead of reducing to normal form, {@link defEq}
    /// can detect mismatching heads as soon as possible, without computing both terms in full.
    public static @Closed Term whnf(Context cx, @Closed Term term) {
        return switch (term) {
            case Term.Binder<?> _, Term.Univ _ -> term;
            case Term.Local(Term.LocalId id, _) -> {
                Context.Entry entry = cx.expectLocal(id);
                if (entry.value() == null) {
                    yield term;
                } else {
                    yield whnf(cx, entry.value());
                }
            }
            case Term.Const(String name, _) -> {
                Context.Entry entry = cx.expectConst(name);
                if (entry.value() == null) {
                    yield term;
                } else {
                    yield whnf(cx, entry.value());
                }
            }
            case Term.Bound _ ->
                throw new IllegalArgumentException("Bound variable in @Closed term: " + term);
            case Term.App(Term func, ImmutableSeq<Term> args, SourceLoc loc) -> {
                Term head = whnf(cx, func);
                int index = 0;
                while (index < args.size() && head instanceof Term.Lam lam) {
                    head = whnf(cx, instBinder(lam, args.get(index)));
                    index++;
                }
                yield index == args.size() ? head : Term.app(head, args.drop(index), loc);
            }
        };
    }

    /// Computes the β-normal form: the term obtained by repeatedly contracting β-redexes until
    /// no more remain.
    public static @Closed Term nf(Context cx, @Closed Term term) {
        return switch (term) {
            case Term.Univ _ -> term;
            case Term.Local(Term.LocalId id, _) -> {
                Context.Entry entry = cx.expectLocal(id);
                if (entry.value() == null) {
                    yield term;
                } else {
                    yield nf(cx, entry.value());
                }
            }
            case Term.Const(String name, _) -> {
                Context.Entry entry = cx.expectConst(name);
                if (entry.value() == null) {
                    yield term;
                } else {
                    yield nf(cx, entry.value());
                }
            }
            case Term.Bound _ ->
                throw new AssertionError("Bound variable in @Closed term: " + term);
            case Term.App(Term func, ImmutableSeq<Term> args, SourceLoc loc) -> {
                Term iter = nf(cx, func);
                ImmutableSeq<Term> newArgs = args.map(arg -> nf(cx, arg));
                int index = 0;
                while (index < newArgs.size() && iter instanceof Term.Lam lam) {
                    iter = nf(cx, instBinder(lam, newArgs.get(index)));
                    index++;
                }
                yield index == newArgs.size() ? iter : Term.app(iter, newArgs.drop(index), loc);
            }
            case Term.Binder<?> binder -> {
                Term newType = nf(cx, binder.type());
                Term.LocalId var = Term.localId(binder.varName());
                Context cxBody = cx.fork().register(var, newType);
                Term newBody = close(nf(cxBody, open(binder.body(), var)), var);
                yield binder.recreate(binder.varName(), newType, newBody, binder.loc());
            }
        };
    }

    /// Computes the βη-normal form: the {@linkplain #nf β-normal form} with every η-redex
    /// {@linkplain #etaContract contracted}.
    ///
    /// Two well-typed terms of the same type are {@linkplain #defEq definitionally equal} iff
    /// their βη-normal forms are α-equivalent ({@link Term#equals}. Only makes sense for
    /// well-typed terms; see {@link #etaContract}.
    public static @Closed Term nfEta(Context cx, @Closed Term term) {
        return etaContract(nf(cx, term));
    }

    /// Contracts every η-redex `λx:A. f a₁ … aₙ x` (where `x` does not occur in
    /// `f a₁ … aₙ`) to `f a₁ … aₙ`, bottom-up.
    ///
    /// Intended to be applied to the result of {@link #nf}, yielding a βη-normal form usable as
    /// a reference for {@link #defEq}. In a β-normal term every application head is rigid, so
    /// contraction never creates new β-redexes and a single bottom-up pass suffices.
    ///
    /// Contraction discards the domain annotation `A`, so the result only makes sense
    /// for well-typed terms.
    public static @Closed Term etaContract(@Closed Term term) {
        return switch (term) {
            case Term.Var _, Term.Univ _ -> term;
            case Term.App(Term func, ImmutableSeq<Term> args, SourceLoc loc) ->
                Term.app(etaContract(func), args.map(Checker::etaContract), loc);
            case Term.Binder<?> binder -> {
                Term newType = etaContract(binder.type());
                Term.LocalId var = Term.localId(binder.varName());
                Term newBody = etaContract(open(binder.body(), var));
                if (binder instanceof Term.Lam
                    && newBody instanceof Term.App(Term func,
                                                   ImmutableSeq<Term> args,
                                                   SourceLoc loc)
                    && args.getLast() instanceof Term.Local(Term.LocalId last, _)
                    && last == var)
                {
                    Term rest = args.size() == 1
                        ? func
                        : Term.app(func, args.dropLast(1), loc);
                    if (!occurs(rest, var)) {
                        yield rest;
                    }
                }
                yield binder.recreate(binder.varName(), newType, close(newBody, var), binder.loc());
            }
        };
    }

    @FunctionalInterface
    public interface SubstPred {
        boolean test(Term.Var var, int depth);
    }

    @FunctionalInterface
    public interface SubstTransform {
        Term apply(Term.Var var, int depth);
    }

    public static @Closed Term subst(@Closed Term term, SubstPred pred, SubstTransform trans) {
        return subst(term, pred, trans, 0);
    }

    public static @Closed Term open(@Closed Term term, Term.LocalId id) {
        SubstPred pred = (var, depth) -> var instanceof Term.Bound(int dbi, _) && dbi == depth;
        SubstTransform trans = (var, _) -> Term.local(id, var.loc());
        return subst(term, pred, trans);
    }

    public static @Closed Term close(@Closed Term term, Term.LocalId id) {
        SubstPred pred = (var, _) -> var instanceof Term.Local(Term.LocalId id1, _) && id1 == id;
        SubstTransform trans = (var, depth) -> Term.bound(depth, var.loc());
        return subst(term, pred, trans);
    }

    public static @Closed Term inst(Term body, @Closed Term image) {
        SubstPred pred = (var, depth) -> var instanceof Term.Bound(int dbi, _) && dbi == depth;
        SubstTransform trans = (_, _) -> image;
        return subst(body, pred, trans);
    }

    public static @Closed Term instBinder(Term.Binder<?> binder, @Closed Term image) {
        return inst(binder.body(), image);
    }

    private static @Closed Term subst(Term term, SubstPred pred, SubstTransform trans, int depth) {
        return switch (term) {
            case Term.Var var -> {
                if (pred.test(var, depth)) {
                    yield trans.apply(var, depth);
                } else {
                    yield term;
                }
            }
            case Term.App(Term func, ImmutableSeq<Term> args, SourceLoc loc) -> {
                Term newFunc = subst(func, pred, trans, depth);
                ImmutableSeq<Term> newArgs = args.map(arg -> subst(arg, pred, trans, depth));
                yield Term.app(newFunc, newArgs, loc);
            }
            case Term.Binder<?> binder -> {
                Term newType = subst(binder.type(), pred, trans, depth);
                Term newBody = subst(binder.body(), pred, trans, depth + 1);
                yield binder.recreate(binder.varName(), newType, newBody, binder.loc());
            }
            default -> term;
        };
    }

    private static boolean occurs(Term term, Term.LocalId id) {
        return switch (term) {
            case Term.Local(Term.LocalId id1, _) -> id1 == id;
            case Term.Const _, Term.Bound _, Term.Univ _ -> false;
            case Term.App(Term func, ImmutableSeq<Term> args, _) ->
                occurs(func, id) || args.anyMatch(arg -> occurs(arg, id));
            case Term.Binder<?> binder ->
                occurs(binder.type(), id) || occurs(binder.body(), id);
        };
    }

    private Checker() {
        throw new AssertionError("No " + Checker.class.getCanonicalName() + "instances");
    }
}
